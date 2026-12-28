"""Validate and upload Birdy's localized Google Play Store listing texts and PNG assets."""

import argparse
import json
import os
import struct
import sys
from pathlib import Path
from urllib.parse import quote


SCOPE = "https://www.googleapis.com/auth/androidpublisher"
PNG_MAGIC = b"\x89PNG\r\n\x1a\n"

ICON_SIZE = (512, 512)
ICON_MAX_BYTES = 1_048_576
FEATURE_SIZE = (1024, 500)
FEATURE_MAX_BYTES = 15_728_640
SCREENSHOT_SIZE = (1080, 1920)
SCREENSHOT_MAX_BYTES = 8_388_608


def read_png_dimensions(path: Path) -> tuple[int, int, int]:
    if not path.is_file():
        raise SystemExit(f"Image file not found: {path}")
    data = path.read_bytes()
    if len(data) < 24 or data[:8] != PNG_MAGIC or data[12:16] != b"IHDR":
        raise SystemExit(f"Invalid PNG file: {path}")
    width, height = struct.unpack(">II", data[16:24])
    return width, height, len(data)


def validate_png(path: Path, expected_size: tuple[int, int], max_bytes: int, label: str) -> None:
    width, height, size = read_png_dimensions(path)
    if (width, height) != expected_size:
        raise SystemExit(
            f"{label} ({path}) must be {expected_size[0]}x{expected_size[1]}, got {width}x{height}"
        )
    if size > max_bytes:
        raise SystemExit(
            f"{label} ({path}) exceeds max size of {max_bytes} bytes (got {size} bytes)"
        )
    print(f"  OK {label}: {path} ({width}x{height}, {size:,} B)")


def validate_locale(
    locale: str, entry: dict, root: Path, skip_texts: bool, skip_images: bool
) -> None:
    print(f"Validating {locale}...")
    if not skip_texts:
        title = entry.get("title", "")
        short_desc = entry.get("shortDescription", "")
        full_desc = entry.get("fullDescription", "")
        if not title or len(title) > 30:
            raise SystemExit(f"{locale}: title must be 1..30 chars (got {len(title)})")
        if not short_desc or len(short_desc) > 80:
            raise SystemExit(
                f"{locale}: shortDescription must be 1..80 chars (got {len(short_desc)})"
            )
        if not full_desc or len(full_desc) > 4000:
            raise SystemExit(
                f"{locale}: fullDescription must be 1..4000 chars (got {len(full_desc)})"
            )
        if "**" in full_desc:
            raise SystemExit(f"{locale}: fullDescription contains literal Markdown '**' markers")
        print(
            f"  OK texts: title={len(title)}/30, short={len(short_desc)}/80, full={len(full_desc)}/4000"
        )

    if not skip_images:
        icon_path = root / entry["icon"]
        feature_path = root / entry["featureGraphic"]
        screenshots = [root / p for p in entry.get("phoneScreenshots", [])]
        if not (2 <= len(screenshots) <= 8):
            raise SystemExit(
                f"{locale}: phoneScreenshots must contain 2..8 PNGs (got {len(screenshots)})"
            )
        validate_png(icon_path, ICON_SIZE, ICON_MAX_BYTES, f"{locale} icon")
        validate_png(feature_path, FEATURE_SIZE, FEATURE_MAX_BYTES, f"{locale} featureGraphic")
        for idx, shot in enumerate(screenshots, start=1):
            validate_png(
                shot, SCREENSHOT_SIZE, SCREENSHOT_MAX_BYTES, f"{locale} phoneScreenshot[{idx}]"
            )


def request(session, method: str, url: str, allow_404: bool = False, **kwargs):
    response = session.request(method, url, timeout=120, **kwargs)
    if allow_404 and response.status_code == 404:
        return None
    if not response.ok:
        hint = ""
        if response.status_code == 400 and "changesNotSentForReview" in response.text:
            hint = "\nHint: re-run with --changes-not-sent-for-review."
        raise SystemExit(
            f"Google Play API {method} failed ({response.status_code}): {response.text}{hint}"
        )
    return response.json() if response.content else {}


def replace_images(session, package: str, edit_id: str, locale: str, image_type: str, paths: list[Path]) -> None:
    enc_locale = quote(locale, safe="")
    enc_type = quote(image_type, safe="")
    base = f"https://androidpublisher.googleapis.com/androidpublisher/v3/applications/{package}/edits/{edit_id}/listings/{enc_locale}/{enc_type}"
    upload_url = f"https://androidpublisher.googleapis.com/upload/androidpublisher/v3/applications/{package}/edits/{edit_id}/listings/{enc_locale}/{enc_type}?uploadType=media"
    request(session, "DELETE", base, allow_404=True)
    for path in paths:
        request(session, "POST", upload_url, data=path.read_bytes(), headers={"Content-Type": "image/png"})
        print(f"  Uploaded {locale} {image_type}: {path}")


def main() -> None:
    parser = argparse.ArgumentParser(description="Validate and upload Google Play Store listing.")
    parser.add_argument("--config", default="docs/store/listing.json", help="Path to listing JSON config")
    parser.add_argument("--locales", default="", help="Comma-separated locale subset (default: all)")
    parser.add_argument("--dry-run", action="store_true", help="Validate only; do not call Google Play API")
    parser.add_argument("--skip-texts", action="store_true", help="Do not upload title/short/full descriptions")
    parser.add_argument("--skip-images", action="store_true", help="Do not upload icon/feature/screenshots")
    parser.add_argument(
        "--changes-not-sent-for-review",
        action="store_true",
        help="Commit edit with ?changesNotSentForReview=true",
    )
    args = parser.parse_args()

    if args.skip_texts and args.skip_images:
        raise SystemExit("Nothing to do: both --skip-texts and --skip-images were set.")

    root = Path(__file__).resolve().parents[1]
    config_path = Path(args.config)
    if not config_path.is_absolute():
        config_path = root / config_path
    config = json.loads(config_path.read_text(encoding="utf-8"))
    package = config["packageName"]
    all_locales: dict = config["locales"]

    selected = (
        [item.strip() for item in args.locales.split(",") if item.strip()]
        if args.locales.strip()
        else list(all_locales.keys())
    )
    unknown = [loc for loc in selected if loc not in all_locales]
    if unknown:
        raise SystemExit(f"Unknown locales: {unknown}. Available: {sorted(all_locales.keys())}")

    for locale in selected:
        validate_locale(locale, all_locales[locale], root, args.skip_texts, args.skip_images)

    if args.dry_run:
        print(f"DRY-RUN PASS: {package} ({', '.join(selected)})")
        return

    raw_creds = os.environ.get("PLAY_SERVICE_ACCOUNT_JSON", "")
    if not raw_creds:
        raise SystemExit("Missing PLAY_SERVICE_ACCOUNT_JSON environment variable.")

    from google.auth.transport.requests import AuthorizedSession
    from google.oauth2 import service_account

    credentials = service_account.Credentials.from_service_account_info(
        json.loads(raw_creds), scopes=[SCOPE]
    )
    session = AuthorizedSession(credentials)
    base = f"https://androidpublisher.googleapis.com/androidpublisher/v3/applications/{package}/edits"
    edit_id = request(session, "POST", base, json={})["id"]
    print(f"Created Play edit {edit_id} for {package}")

    for locale in selected:
        entry = all_locales[locale]
        enc_locale = quote(locale, safe="")
        if not args.skip_texts:
            payload = {
                "language": locale,
                "title": entry["title"],
                "shortDescription": entry["shortDescription"],
                "fullDescription": entry["fullDescription"],
            }
            request(session, "PUT", f"{base}/{edit_id}/listings/{enc_locale}", json=payload)
            print(f"  Updated texts for {locale}")

        if not args.skip_images:
            replace_images(session, package, edit_id, locale, "icon", [root / entry["icon"]])
            replace_images(
                session, package, edit_id, locale, "featureGraphic", [root / entry["featureGraphic"]]
            )
            shots = [root / p for p in entry["phoneScreenshots"]]
            replace_images(session, package, edit_id, locale, "phoneScreenshots", shots)

    commit_url = f"{base}/{edit_id}:commit"
    if args.changes_not_sent_for_review:
        commit_url += "?changesNotSentForReview=true"
    request(session, "POST", commit_url, json={})
    print(f"Committed Play Store listing edit {edit_id} for {', '.join(selected)}")


if __name__ == "__main__":
    main()
