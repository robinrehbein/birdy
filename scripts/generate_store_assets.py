#!/usr/bin/env python3
"""Generate localized 1080x1920 Play Store screenshot assets for Birdy.

Composites bold localized Action Headlines, pill badges, sunburst sky backdrops,
and rounded phone frames onto native screenshots from `native/build/shots/`
(or `docs/native/visual/native/`) into `docs/store/generated/<lang>/`.

Rendering backends:
1. Pillow (`PIL`) when installed (recommended for Linux/CI: `pip install pillow`).
2. macOS CoreGraphics + CoreText via `swift` when Pillow is unavailable on macOS.
"""

from __future__ import annotations

import argparse
import json
import math
import os
import shutil
import subprocess
import sys
import tempfile
from dataclasses import dataclass
from pathlib import Path
from typing import Dict, List, Optional, Tuple


OUT_W = 1080
OUT_H = 1920

REPO_ROOT = Path(__file__).resolve().parent.parent
DEFAULT_SHOT_DIRS = [
    REPO_ROOT / "native" / "build" / "shots",
    REPO_ROOT / "docs" / "native" / "visual" / "native",
]
DEFAULT_OUT_DIR = REPO_ROOT / "docs" / "store" / "generated"
FONT_DIR = REPO_ROOT / "native" / "shared" / "src" / "commonMain" / "composeResources" / "font"
DISPLAY_FONT = FONT_DIR / "lilita_one.ttf"
BODY_FONT = FONT_DIR / "fredoka_semibold.ttf"


@dataclass(frozen=True)
class SlideSpec:
    output_name: str
    source_candidates: Tuple[str, ...]
    line1: str
    line2: str
    badge: str
    top_hex: str = "#7BC9E8"
    bottom_hex: str = "#F5E7C6"


SLIDES: Dict[str, List[SlideSpec]] = {
    "de": [
        SlideSpec(
            "screenshot-1-menu.png",
            ("01-menu.png",),
            "Tippen. Ausweichen.",
            "Durchfliegen.",
            "Ein Finger · 100 % Arcade",
        ),
        SlideSpec(
            "screenshot-2-park.png",
            ("08-run-park.png",),
            "Rasante Flüge",
            "auf drei Spuren",
            "Dynamischer Stadtpark",
        ),
        SlideSpec(
            "screenshot-3-herbstwald.png",
            ("09-zone-2.png",),
            "Vier lebendige",
            "Tageszeiten & Zonen",
            "Eigener Beat pro Zone",
        ),
        SlideSpec(
            "screenshot-4-kaktus.png",
            ("11-cactus.png",),
            "Knapp vorbei!",
            "Combo & Kakteen",
            "Weiche im Takt aus",
        ),
        SlideSpec(
            "screenshot-5-regenbogen.png",
            ("13-power-star.png",),
            "Starkes Tempo",
            "mit Power-ups",
            "Regenbogen · Magnet · Mini",
        ),
        SlideSpec(
            "screenshot-6-shop.png",
            ("02-shop-skins.png",),
            "Bau deinen",
            "eigenen Vogel",
            "Farben · Hüte · Spuren",
        ),
        SlideSpec(
            "screenshot-7-welten.png",
            ("04-shop-worlds.png",),
            "Neue Welten",
            "& Ligen erobern",
            "Winter · Südsee · Zuckerland",
        ),
    ],
    "en": [
        SlideSpec(
            "screenshot-1-menu.png",
            ("24-menu-en.png", "01-menu.png"),
            "Tap. Swipe.",
            "Fly Through.",
            "One Finger · Pure Arcade",
        ),
        SlideSpec(
            "screenshot-2-park.png",
            ("08-run-park.png",),
            "Fast-Paced",
            "3-Lane Action",
            "Dynamic City Park",
        ),
        SlideSpec(
            "screenshot-3-herbstwald.png",
            ("09-zone-2.png",),
            "Four Vibrant",
            "Zones & Beats",
            "Fresh Obstacles Ahead",
        ),
        SlideSpec(
            "screenshot-4-kaktus.png",
            ("11-cactus.png",),
            "Close Call!",
            "Combos & Cacti",
            "Dodge on the Beat",
        ),
        SlideSpec(
            "screenshot-5-regenbogen.png",
            ("13-power-star.png",),
            "Boost Your Run",
            "With Power-Ups",
            "Rainbow · Magnet · Mini",
        ),
        SlideSpec(
            "screenshot-6-shop.png",
            ("02-shop-skins.png",),
            "Customize",
            "Your Own Bird",
            "Colours · Hats · Trails",
        ),
        SlideSpec(
            "screenshot-7-welten.png",
            ("04-shop-worlds.png",),
            "Unlock Worlds",
            "& Climb Leagues",
            "Winter · Tropics · Candy",
        ),
    ],
}


def find_source_dir(explicit: Optional[Path]) -> Optional[Path]:
    candidates = [explicit] if explicit else DEFAULT_SHOT_DIRS
    for d in candidates:
        if d and d.is_dir() and any(d.glob("*.png")):
            return d
    return None


def resolve_source_image(shot_dir: Path, candidates: Tuple[str, ...]) -> Optional[Path]:
    for name in candidates:
        path = shot_dir / name
        if path.is_file():
            return path
    return None


def hex_to_rgb(hex_color: str) -> Tuple[int, int, int]:
    h = hex_color.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16))


def has_pillow() -> bool:
    try:
        import PIL  # noqa: F401
        from PIL import Image, ImageDraw, ImageFont  # noqa: F401
        return True
    except ImportError:
        return False


def has_swift() -> bool:
    return sys.platform == "darwin" and shutil.which("swift") is not None


def render_with_pillow(jobs: List[dict]) -> None:
    from PIL import Image, ImageDraw, ImageFont

    display_font_path = str(DISPLAY_FONT) if DISPLAY_FONT.is_file() else None
    body_font_path = str(BODY_FONT) if BODY_FONT.is_file() else None

    def load_font(path: Optional[str], size: int):
        if path:
            return ImageFont.truetype(path, size)
        return ImageFont.load_default()

    font_h1 = load_font(display_font_path, 92)
    font_h2 = load_font(display_font_path, 92)
    font_badge = load_font(body_font_path, 38)

    ink = (84, 56, 71, 255)
    gold = (252, 184, 0, 255)
    white = (255, 255, 255, 255)

    for job in jobs:
        top_rgb = hex_to_rgb(job["top_hex"])
        bot_rgb = hex_to_rgb(job["bottom_hex"])
        canvas = Image.new("RGBA", (OUT_W, OUT_H))
        draw = ImageDraw.Draw(canvas)

        # Vertical gradient background
        for y in range(OUT_H):
            t = y / (OUT_H - 1)
            r = int(top_rgb[0] * (1 - t) + bot_rgb[0] * t)
            g = int(top_rgb[1] * (1 - t) + bot_rgb[1] * t)
            b = int(top_rgb[2] * (1 - t) + bot_rgb[2] * t)
            draw.line([(0, y), (OUT_W, y)], fill=(r, g, b, 255))

        # Subtle sunburst rays centered behind headline/frame
        cx, cy = OUT_W // 2, 540
        ray_layer = Image.new("RGBA", (OUT_W, OUT_H), (0, 0, 0, 0))
        ray_draw = ImageDraw.Draw(ray_layer)
        num_rays = 18
        radius = 2000
        for i in range(num_rays):
            a0 = (2 * math.pi * i) / num_rays
            a1 = a0 + (math.pi / num_rays)
            p1 = (cx + radius * math.cos(a0), cy + radius * math.sin(a0))
            p2 = (cx + radius * math.cos(a1), cy + radius * math.sin(a1))
            ray_draw.polygon([(cx, cy), p1, p2], fill=(255, 255, 255, 22))
        canvas = Image.alpha_composite(canvas, ray_layer)
        draw = ImageDraw.Draw(canvas)

        # Action headlines with bold ink stroke
        def draw_outlined_center(text: str, y: int, font, fill):
            bbox = draw.textbbox((0, 0), text, font=font)
            tw = bbox[2] - bbox[0]
            x = (OUT_W - tw) // 2
            draw.text((x, y), text, font=font, fill=fill, stroke_width=8, stroke_fill=ink)

        draw_outlined_center(job["line1"], 76, font_h1, white)
        draw_outlined_center(job["line2"], 178, font_h2, gold)

        # Pill badge
        badge_text = job["badge"]
        bb = draw.textbbox((0, 0), badge_text, font=font_badge)
        bw = bb[2] - bb[0]
        bh = bb[3] - bb[1]
        pill_w = bw + 68
        pill_h = max(62, bh + 28)
        px0 = (OUT_W - pill_w) // 2
        py0 = 304
        draw.rounded_rectangle([px0, py0, px0 + pill_w, py0 + pill_h], radius=pill_h // 2, fill=ink)
        draw.text(
            (px0 + (pill_w - bw) // 2, py0 + (pill_h - bh) // 2 - 4),
            badge_text,
            font=font_badge,
            fill=white,
        )

        # Phone frame + screenshot crop (exact 9:16 inner screen so nothing clips on the sides)
        shot = Image.open(job["src"]).convert("RGBA")
        bezel = 16
        inner_w = 792
        inner_h = 1408
        frame_w = inner_w + bezel * 2
        frame_h = inner_h + bezel * 2
        frame_x = (OUT_W - frame_w) // 2
        frame_y = 426
        corner = 56

        # Drop shadow
        shadow = Image.new("RGBA", (OUT_W, OUT_H), (0, 0, 0, 0))
        sd = ImageDraw.Draw(shadow)
        sd.rounded_rectangle(
            [frame_x + 12, frame_y + 20, frame_x + frame_w + 12, frame_y + frame_h + 20],
            radius=corner,
            fill=(42, 26, 36, 95),
        )
        canvas = Image.alpha_composite(canvas, shadow)
        draw = ImageDraw.Draw(canvas)

        # Outer bezel
        draw.rounded_rectangle(
            [frame_x, frame_y, frame_x + frame_w, frame_y + frame_h],
            radius=corner,
            fill=ink,
        )

        inner_w = frame_w - bezel * 2
        inner_h = frame_h - bezel * 2
        # Aspect-fill crop
        scale = max(inner_w / shot.width, inner_h / shot.height)
        resized = shot.resize((int(round(shot.width * scale)), int(round(shot.height * scale))), Image.Resampling.LANCZOS)
        crop_x = (resized.width - inner_w) // 2
        crop_y = (resized.height - inner_h) // 2
        cropped = resized.crop((crop_x, crop_y, crop_x + inner_w, crop_y + inner_h))

        mask = Image.new("L", (inner_w, inner_h), 0)
        ImageDraw.Draw(mask).rounded_rectangle([0, 0, inner_w, inner_h], radius=corner - bezel // 2, fill=255)
        canvas.paste(cropped, (frame_x + bezel, frame_y + bezel), mask)

        out_path = Path(job["dst"])
        out_path.parent.mkdir(parents=True, exist_ok=True)
        canvas.convert("RGB").save(out_path, "PNG", optimize=True)


SWIFT_RENDERER = r"""
import Foundation
import AppKit
import CoreGraphics
import CoreText

struct Job: Decodable {
    let src: String
    let dst: String
    let line1: String
    let line2: String
    let badge: String
    let top_hex: String
    let bottom_hex: String
}

func parseHex(_ hex: String) -> (CGFloat, CGFloat, CGFloat) {
    let clean = hex.trimmingCharacters(in: CharacterSet(charactersIn: "#"))
    var val: UInt64 = 0
    Scanner(string: clean).scanHexInt64(&val)
    return (
        CGFloat((val >> 16) & 0xFF) / 255.0,
        CGFloat((val >> 8) & 0xFF) / 255.0,
        CGFloat(val & 0xFF) / 255.0
    )
}

func loadCustomFont(path: String, size: CGFloat, fallback: String) -> CTFont {
    let url = URL(fileURLWithPath: path) as CFURL
    if let descs = CTFontManagerCreateFontDescriptorsFromURL(url) as? [CTFontDescriptor],
       let first = descs.first {
        return CTFontCreateWithFontDescriptor(first, size, nil)
    }
    return CTFontCreateWithName(fallback as CFString, size, nil)
}

func drawCenteredText(
    ctx: CGContext,
    text: String,
    font: CTFont,
    centerYFromTop: CGFloat,
    width: CGFloat,
    height: CGFloat,
    fillColor: CGColor,
    strokeColor: CGColor?,
    strokeWidth: CGFloat
) {
    if let sc = strokeColor, strokeWidth > 0 {
        ctx.saveGState()
        ctx.setLineJoin(.round)
        ctx.setLineCap(.round)
        let strokeAttrs: [NSAttributedString.Key: Any] = [
            .font: font,
            .foregroundColor: sc,
            .strokeColor: sc,
            .strokeWidth: strokeWidth,
        ]
        let strokeAttrStr = NSAttributedString(string: text, attributes: strokeAttrs)
        let strokeLine = CTLineCreateWithAttributedString(strokeAttrStr)
        let bounds = CTLineGetBoundsWithOptions(strokeLine, .useOpticalBounds)
        let x = (width - bounds.width) / 2.0 - bounds.origin.x
        let y = height - centerYFromTop - bounds.height / 2.0 - bounds.origin.y / 2.0
        ctx.textPosition = CGPoint(x: x, y: y)
        CTLineDraw(strokeLine, ctx)
        ctx.restoreGState()
    }

    let fillAttrs: [NSAttributedString.Key: Any] = [
        .font: font,
        .foregroundColor: fillColor,
    ]
    let fillAttrStr = NSAttributedString(string: text, attributes: fillAttrs)
    let fillLine = CTLineCreateWithAttributedString(fillAttrStr)
    let bounds = CTLineGetBoundsWithOptions(fillLine, .useOpticalBounds)
    let x = (width - bounds.width) / 2.0 - bounds.origin.x
    let y = height - centerYFromTop - bounds.height / 2.0 - bounds.origin.y / 2.0
    ctx.textPosition = CGPoint(x: x, y: y)
    CTLineDraw(fillLine, ctx)
}

func addRoundedRect(ctx: CGContext, rect: CGRect, radius: CGFloat) {
    let path = CGPath(roundedRect: rect, cornerWidth: radius, cornerHeight: radius, transform: nil)
    ctx.addPath(path)
}

let args = CommandLine.arguments
guard args.count >= 4 else {
    fputs("Usage: swift renderer.swift <jobs.json> <display.ttf> <body.ttf>\n", stderr)
    exit(2)
}

let data = try Data(contentsOf: URL(fileURLWithPath: args[1]))
let jobs = try JSONDecoder().decode([Job].self, from: data)
let displayFont1 = loadCustomFont(path: args[2], size: 88, fallback: "Helvetica-Bold")
let bodyFont = loadCustomFont(path: args[3], size: 36, fallback: "Helvetica-Bold")

let W: CGFloat = 1080
let H: CGFloat = 1920
let cs = CGColorSpaceCreateDeviceRGB()
let ink = CGColor(colorSpace: cs, components: [84/255, 56/255, 71/255, 1])!
let gold = CGColor(colorSpace: cs, components: [252/255, 184/255, 0/255, 1])!
let white = CGColor(colorSpace: cs, components: [1, 1, 1, 1])!

for job in jobs {
    guard let ctx = CGContext(
        data: nil,
        width: Int(W),
        height: Int(H),
        bitsPerComponent: 8,
        bytesPerRow: Int(W) * 4,
        space: cs,
        bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue
    ) else {
        fputs("Failed to create CGContext\n", stderr)
        exit(1)
    }

    let (tr, tg, tb) = parseHex(job.top_hex)
    let (br, bg, bb) = parseHex(job.bottom_hex)
    let topCol = CGColor(colorSpace: cs, components: [tr, tg, tb, 1])!
    let botCol = CGColor(colorSpace: cs, components: [br, bg, bb, 1])!
    if let grad = CGGradient(colorsSpace: cs, colors: [topCol, botCol] as CFArray, locations: [0, 1]) {
        ctx.drawLinearGradient(grad, start: CGPoint(x: 0, y: H), end: CGPoint(x: 0, y: 0), options: [])
    }

    // Sunburst rays
    ctx.saveGState()
    ctx.setFillColor(CGColor(colorSpace: cs, components: [1, 1, 1, 0.09])!)
    let cx = W / 2.0
    let cy = H - 520.0
    let rays = 18
    let rad: CGFloat = 2200
    for i in 0..<rays {
        let a0 = (2.0 * CGFloat.pi * CGFloat(i)) / CGFloat(rays)
        let a1 = a0 + CGFloat.pi / CGFloat(rays)
        ctx.move(to: CGPoint(x: cx, y: cy))
        ctx.addLine(to: CGPoint(x: cx + rad * cos(a0), y: cy + rad * sin(a0)))
        ctx.addLine(to: CGPoint(x: cx + rad * cos(a1), y: cy + rad * sin(a1)))
        ctx.closePath()
        ctx.fillPath()
    }
    ctx.restoreGState()

    // Headlines
    drawCenteredText(ctx: ctx, text: job.line1, font: displayFont1, centerYFromTop: 122, width: W, height: H, fillColor: white, strokeColor: ink, strokeWidth: 16)
    drawCenteredText(ctx: ctx, text: job.line2, font: displayFont1, centerYFromTop: 222, width: W, height: H, fillColor: gold, strokeColor: ink, strokeWidth: 16)

    // Badge pill
    let badgeAttr = NSAttributedString(string: job.badge, attributes: [.font: bodyFont, .foregroundColor: white])
    let badgeLine = CTLineCreateWithAttributedString(badgeAttr)
    let bBounds = CTLineGetBoundsWithOptions(badgeLine, .useOpticalBounds)
    let pillW = bBounds.width + 72
    let pillH: CGFloat = 64
    let pillX = (W - pillW) / 2.0
    let pillYTop: CGFloat = 304
    let pillRect = CGRect(x: pillX, y: H - pillYTop - pillH, width: pillW, height: pillH)
    ctx.setFillColor(ink)
    addRoundedRect(ctx: ctx, rect: pillRect, radius: pillH / 2.0)
    ctx.fillPath()
    drawCenteredText(ctx: ctx, text: job.badge, font: bodyFont, centerYFromTop: pillYTop + pillH / 2.0, width: W, height: H, fillColor: white, strokeColor: nil, strokeWidth: 0)

    // Phone frame (exact 9:16 inner screen so nothing clips on the sides)
    let bezel: CGFloat = 16
    let innerW: CGFloat = 792
    let innerH: CGFloat = 1408
    let frameW: CGFloat = innerW + bezel * 2
    let frameH: CGFloat = innerH + bezel * 2
    let frameX = (W - frameW) / 2.0
    let frameYTop: CGFloat = 426
    let frameRect = CGRect(x: frameX, y: H - frameYTop - frameH, width: frameW, height: frameH)
    let shadowRect = frameRect.offsetBy(dx: 12, dy: -20)
    ctx.setFillColor(CGColor(colorSpace: cs, components: [42/255, 26/255, 36/255, 0.36])!)
    addRoundedRect(ctx: ctx, rect: shadowRect, radius: 56)
    ctx.fillPath()

    ctx.setFillColor(ink)
    addRoundedRect(ctx: ctx, rect: frameRect, radius: 56)
    ctx.fillPath()

    // Screenshot clipped inside bezel
    let innerRect = frameRect.insetBy(dx: bezel, dy: bezel)
    if let nsImg = NSImage(contentsOfFile: job.src),
       let cgImg = nsImg.cgImage(forProposedRect: nil, context: nil, hints: nil) {
        ctx.saveGState()
        addRoundedRect(ctx: ctx, rect: innerRect, radius: 44)
        ctx.clip()
        let imgW = CGFloat(cgImg.width)
        let imgH = CGFloat(cgImg.height)
        let scale = max(innerRect.width / imgW, innerRect.height / imgH)
        let drawW = imgW * scale
        let drawH = imgH * scale
        let drawRect = CGRect(
            x: innerRect.midX - drawW / 2.0,
            y: innerRect.midY - drawH / 2.0,
            width: drawW,
            height: drawH
        )
        ctx.interpolationQuality = .high
        ctx.draw(cgImg, in: drawRect)
        ctx.restoreGState()
    } else {
        fputs("Warning: could not load screenshot \(job.src)\n", stderr)
    }

    // Write PNG
    let dstURL = URL(fileURLWithPath: job.dst)
    try FileManager.default.createDirectory(at: dstURL.deletingLastPathComponent(), withIntermediateDirectories: true)
    if let outImg = ctx.makeImage() {
        let rep = NSBitmapImageRep(cgImage: outImg)
        if let pngData = rep.representation(using: .png, properties: [:]) {
            try pngData.write(to: dstURL)
        }
    }
}
"""


def render_with_swift(jobs: List[dict]) -> None:
    with tempfile.TemporaryDirectory(prefix="birdy_store_") as tmp:
        tmp_path = Path(tmp)
        swift_file = tmp_path / "render.swift"
        jobs_file = tmp_path / "jobs.json"
        swift_file.write_text(SWIFT_RENDERER, encoding="utf-8")
        jobs_file.write_text(json.dumps(jobs), encoding="utf-8")
        proc = subprocess.run(
            ["swift", str(swift_file), str(jobs_file), str(DISPLAY_FONT), str(BODY_FONT)],
            capture_output=True,
            text=True,
        )
        if proc.returncode != 0:
            raise RuntimeError(f"Swift renderer failed (exit {proc.returncode}):\n{proc.stderr}")


def main(argv: Optional[List[str]] = None) -> int:
    parser = argparse.ArgumentParser(description="Generate localized 1080x1920 Birdy Play Store screenshots.")
    parser.add_argument(
        "--langs",
        nargs="+",
        default=["de", "en"],
        choices=sorted(SLIDES.keys()),
        help="Languages to generate (default: de en)",
    )
    parser.add_argument(
        "--input-dir",
        type=Path,
        default=None,
        help="Directory containing native PNG screenshots (default: native/build/shots/ or docs/native/visual/native/)",
    )
    parser.add_argument(
        "--output-dir",
        type=Path,
        default=DEFAULT_OUT_DIR,
        help=f"Output root directory (default: {DEFAULT_OUT_DIR})",
    )
    parser.add_argument(
        "--check",
        action="store_true",
        help="Check environment dependencies, fonts, and source screenshots without rendering.",
    )
    args = parser.parse_args(argv)

    shot_dir = find_source_dir(args.input_dir)
    pillow_ok = has_pillow()
    swift_ok = has_swift()
    backend = "pillow" if pillow_ok else ("swift-coregraphics" if swift_ok else None)

    print(f"Backend: {backend or 'NONE'}")
    print(f"Fonts: display={'OK' if DISPLAY_FONT.is_file() else 'MISSING'} ({DISPLAY_FONT}), body={'OK' if BODY_FONT.is_file() else 'MISSING'} ({BODY_FONT})")
    print(f"Source dir: {shot_dir or 'NOT FOUND'}")

    if not shot_dir:
        print(
            "ERROR: No native screenshots found. Checked:\n  - "
            + "\n  - ".join(str(p) for p in ([args.input_dir] if args.input_dir else DEFAULT_SHOT_DIRS)),
            file=sys.stderr,
        )
        return 1

    jobs: List[dict] = []
    missing: List[str] = []
    for lang in args.langs:
        for spec in SLIDES[lang]:
            src = resolve_source_image(shot_dir, spec.source_candidates)
            if not src:
                missing.append(f"{lang}/{spec.output_name} (tried {spec.source_candidates})")
                continue
            dst = args.output_dir / lang / spec.output_name
            jobs.append(
                {
                    "lang": lang,
                    "src": str(src),
                    "dst": str(dst),
                    "line1": spec.line1,
                    "line2": spec.line2,
                    "badge": spec.badge,
                    "top_hex": spec.top_hex,
                    "bottom_hex": spec.bottom_hex,
                }
            )

    if missing:
        print("WARNING: Some source screenshots were missing and skipped:", file=sys.stderr)
        for item in missing:
            print(f"  - {item}", file=sys.stderr)

    if args.check:
        print(f"Check complete: {len(jobs)} assets ready to render.")
        return 0 if backend else 1

    if not backend:
        print(
            "ERROR: No image rendering backend is available.\n"
            "Install Pillow in your Python environment:\n"
            f"  {sys.executable} -m pip install pillow\n"
            "Then re-run this script.",
            file=sys.stderr,
        )
        return 1

    if not jobs:
        print("ERROR: Zero screenshots resolved for rendering.", file=sys.stderr)
        return 1

    if pillow_ok:
        render_with_pillow(jobs)
    else:
        render_with_swift(jobs)

    print(f"Generated {len(jobs)} store screenshots (1080x1920) into {args.output_dir}/")
    for job in jobs:
        print(f"  - {job['dst']} <- {Path(job['src']).name}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
