package de.robinrehbein.birdy.meta

/** The eight languages a [LocalizedText] does not carry. Every field is required. */
data class OtherLangs(
    val es: String,
    val pt: String,
    val fr: String,
    val it: String,
    val tr: String,
    val id: String,
    val ja: String,
    val ko: String,
) {
    /** Null for DE/EN, which stay with the catalogue's [LocalizedText]. */
    fun get(lang: Lang): String? = when (lang) {
        Lang.DE, Lang.EN -> null
        Lang.ES -> es
        Lang.PT -> pt
        Lang.FR -> fr
        Lang.IT -> it
        Lang.TR -> tr
        Lang.ID -> id
        Lang.JA -> ja
        Lang.KO -> ko
    }
}

/**
 * Names and texts of catalogue items, zones, achievements and missions in all languages: DE/EN
 * come from the data itself (frozen by the golden fixtures), the rest from [TABLE], keyed
 * `kind:id`, with the English text as fallback. Always resolve through here, not through
 * [LocalizedText.get].
 */
object ContentTexts {
    fun itemName(item: CatalogItem, lang: Lang) = resolve("${item.kind.id}:${item.id}", item.name, lang)
    fun upgradeName(u: Upgrade, lang: Lang) = resolve("upgrade:${u.id}", u.name, lang)
    fun upgradeText(u: Upgrade, lang: Lang) = resolve("upgradeDesc:${u.id}", u.text, lang)
    fun zoneName(z: ZoneBiome, lang: Lang) = resolve("zone:${z.scenery}", z.name, lang)
    fun achievementName(a: Achievement, lang: Lang) = resolve("ach:${a.id}", a.name, lang)
    fun achievementText(a: Achievement, lang: Lang) = resolve("achDesc:${a.id}", a.text, lang)

    /** Table entries carry `{n}` for the goal; every mission goal is at least 2. */
    fun missionText(missionId: String, goal: Int, lang: Lang): String =
        TABLE["mission:$missionId"]?.get(lang)?.replace("{n}", goal.toString())
            ?: Missions.byId(missionId).text(goal).get(lang)

    private fun resolve(key: String, fallback: LocalizedText, lang: Lang): String =
        TABLE[key]?.get(lang) ?: fallback.get(lang)

    private fun t(es: String, pt: String, fr: String, it: String, tr: String, id: String, ja: String, ko: String) =
        OtherLangs(es, pt, fr, it, tr, id, ja, ko)

    val TABLE: Map<String, OtherLangs> = mapOf(
        // skins
        "skin:sunny" to t("Sunny", "Sunny", "Sunny", "Sunny", "Sunny", "Sunny", "サニー", "써니"),
        "skin:sky" to t("Cielo", "Céu", "Ciel", "Cielo", "Gök", "Langit", "そら", "하늘"),
        "skin:cardinal" to t("Cardenal", "Cardeal", "Cardinal", "Cardinale", "Kardinal", "Kardinal", "カーディナル", "홍관조"),
        "skin:robin" to t("Petirrojo", "Pisco", "Rouge-gorge", "Pettirosso", "Kızılgerdan", "Robin", "コマドリ", "울새"),
        "skin:mint" to t("Menta", "Menta", "Menthe", "Menta", "Nane", "Mint", "ミント", "민트"),
        "skin:coral" to t("Coral", "Coral", "Corail", "Corallo", "Mercan", "Koral", "コーラル", "산호"),
        "skin:flamingo" to t("Flamenco", "Flamingo", "Flamant", "Fenicottero", "Flamingo", "Flamingo", "フラミンゴ", "홍학"),
        "skin:parrot" to t("Loro", "Papagaio", "Perroquet", "Pappagallo", "Papağan", "Kakaktua", "オウム", "앵무새"),
        "skin:penguin" to t("Pingüino", "Pinguim", "Pingouin", "Pinguino", "Penguen", "Pinguin", "ペンギン", "펭귄"),
        "skin:night" to t("Búho", "Coruja", "Hibou", "Gufo", "Gece Kuşu", "Burung Hantu", "フクロウ", "올빼미"),
        "skin:snowy" to t("Búho Nival", "Coruja-das-neves", "Harfang", "Gufo Bianco", "Kar Baykuşu", "Hantu Salju", "シロフクロウ", "흰올빼미"),
        "skin:peacock" to t("Pavo Real", "Pavão", "Paon", "Pavone", "Tavus", "Merak", "クジャク", "공작"),
        "skin:gold" to t("Ave Dorada", "Ave Dourada", "Oiseau d'or", "Uccello d'oro", "Altın Kuş", "Burung Emas", "黄金の鳥", "황금새"),
        "skin:toadstool" to t("Seta", "Cogumelo", "Amanite", "Ovolo", "Mantar", "Jamur", "ベニテング", "광대버섯"),
        "skin:basketball" to t("Baloncesto", "Basquete", "Basket", "Basket", "Basketbol", "Bola Basket", "バスケ", "농구공"),
        "skin:football" to t("Fútbol", "Futebol", "Football", "Calcio", "Futbol", "Sepak Bola", "サッカー", "축구공"),
        "skin:water" to t("Agua", "Água", "Eau", "Acqua", "Su", "Air", "ウォーター", "물"),
        "skin:lava" to t("Lava", "Lava", "Lave", "Lava", "Lav", "Lava", "マグマ", "용암"),
        "skin:diamond" to t("Diamante", "Diamante", "Diamant", "Diamante", "Elmas", "Berlian", "ダイヤ", "다이아"),
        "skin:galaxy" to t("Galaxia", "Galáxia", "Galaxie", "Galassia", "Galaksi", "Galaksi", "ギャラクシー", "은하"),
        // patterns
        "pattern:plain" to t("Liso", "Liso", "Uni", "Liscio", "Düz", "Polos", "無地", "민무늬"),
        "pattern:cheeks" to t("Mofletes", "Bochechas", "Joues roses", "Guanciotte", "Al Yanak", "Pipi Merona", "ほっぺ", "볼터치"),
        "pattern:spots" to t("Lunares", "Bolinhas", "Pois", "Pois", "Puantiye", "Totol", "水玉", "물방울"),
        "pattern:stripes" to t("Rayas", "Listras", "Rayures", "Strisce", "Çizgili", "Garis-garis", "しま模様", "줄무늬"),
        "pattern:mask" to t("Antifaz", "Máscara", "Masque", "Mascherina", "Haydut Maske", "Topeng", "覆面", "도둑 가면"),
        "pattern:heart" to t("Corazón", "Coração", "Dos cœur", "Cuore", "Kalp", "Hati", "ハート", "하트"),
        // hats
        "hat:none" to t("Ninguno", "Nenhum", "Aucun", "Nessuno", "Yok", "Tanpa", "なし", "없음"),
        "hat:crest" to t("Penacho", "Topete", "Huppe", "Ciuffo", "Sorguç", "Jambul", "冠羽", "깃털 볏"),
        "hat:flower" to t("Flor", "Flor", "Fleur", "Fiore", "Çiçek", "Bunga", "お花", "꽃"),
        "hat:party" to t("Gorro Fiesta", "Chapéu Festa", "Cotillon", "Cappellino", "Parti Şapkası", "Topi Pesta", "パーティー帽", "고깔모자"),
        "hat:cap" to t("Gorra Hélice", "Boné Hélice", "Hélicasquette", "Berretto Elica", "Pervaneli", "Topi Baling", "プロペラ帽", "프로펠러 모자"),
        "hat:tophat" to t("Chistera", "Cartola", "Haut-de-forme", "Cilindro", "Silindir", "Topi Tinggi", "シルクハット", "실크햇"),
        "hat:viking" to t("Casco Vikingo", "Elmo Viking", "Casque viking", "Elmo Vichingo", "Viking Miğferi", "Helm Viking", "バイキング兜", "바이킹 투구"),
        "hat:crown" to t("Corona", "Coroa", "Couronne", "Corona", "Taç", "Mahkota", "王冠", "왕관"),
        "hat:halo" to t("Aureola", "Auréola", "Auréole", "Aureola", "Hale", "Halo", "天使の輪", "천사 링"),
        // eyes
        "eyes:normal" to t("Ojazos", "Olhões", "Grands yeux", "Occhioni", "İri Gözler", "Mata Bulat", "くりくり目", "왕눈이"),
        "eyes:lashes" to t("Pestañas", "Cílios", "Cils", "Ciglia", "Kirpikler", "Bulu Mata", "まつげ", "속눈썹"),
        "eyes:brows" to t("Decidido", "Decidido", "Déterminé", "Deciso", "Kararlı", "Bertekad", "キリッと", "결의"),
        "eyes:shades" to t("Gafas de Sol", "Óculos de Sol", "Lunettes noires", "Occhiali da Sole", "Güneş Gözlüğü", "Kacamata Hitam", "サングラス", "선글라스"),
        "eyes:hearts" to t("Gafas Corazón", "Óculos Coração", "Lunettes cœur", "Occhiali Cuore", "Kalp Gözlük", "Kacamata Hati", "ハートめがね", "하트 안경"),
        "eyes:goggles" to t("Gafas de Vuelo", "Óculos de Voo", "Lunettes pilote", "Occhialoni", "Pilot Gözlüğü", "Kacamata Pilot", "ゴーグル", "비행 고글"),
        // beaks
        "beak:round" to t("Pico Redondo", "Bico Redondo", "Bec rond", "Becco Tondo", "Yuvarlak Gaga", "Paruh Bulat", "丸くちばし", "둥근 부리"),
        "beak:duck" to t("Pico de Pato", "Bico de Pato", "Bec de canard", "Becco d'Anatra", "Ördek Gagası", "Paruh Bebek", "アヒル口", "오리 부리"),
        "beak:hook" to t("Pico de Águila", "Bico de Águia", "Bec d'aigle", "Becco d'Aquila", "Kartal Gagası", "Paruh Elang", "ワシくちばし", "독수리 부리"),
        "beak:toucan" to t("Tucán", "Tucano", "Toucan", "Tucano", "Tukan", "Tukan", "オオハシ", "큰부리새"),
        // trails
        "trail:none" to t("Sin estela", "Sem rastro", "Aucune", "Nessuna scia", "İz yok", "Tanpa jejak", "なし", "없음"),
        "trail:sparkle" to t("Destellos", "Brilhos", "Étincelles", "Scintille", "Parıltı", "Kilau", "きらめき", "반짝이"),
        "trail:bubbles" to t("Burbujas", "Bolhas", "Bulles", "Bolle", "Baloncuk", "Gelembung", "あわ", "거품"),
        "trail:hearts" to t("Corazones", "Corações", "Cœurs", "Cuoricini", "Kalpler", "Hati", "ハート", "하트"),
        "trail:confetti" to t("Confeti", "Confete", "Confettis", "Coriandoli", "Konfeti", "Konfeti", "紙ふぶき", "색종이"),
        "trail:snow" to t("Copos", "Flocos", "Flocons", "Fiocchi", "Kar Tanesi", "Salju", "雪の結晶", "눈송이"),
        "trail:leaves" to t("Hojas de Otoño", "Folhas de Outono", "Feuilles mortes", "Foglie d'Autunno", "Güz Yaprağı", "Daun Gugur", "落ち葉", "낙엽"),
        "trail:neon" to t("Neón", "Neon", "Néon", "Neon", "Neon", "Neon", "ネオン", "네온"),
        "trail:stardust" to t("Polvo Estelar", "Poeira Estelar", "Poussière d'étoile", "Polvere di Stelle", "Yıldız Tozu", "Debu Bintang", "星くず", "별가루"),
        "trail:rainbow" to t("Arcoíris", "Arco-íris", "Arc-en-ciel", "Arcobaleno", "Gökkuşağı", "Pelangi", "にじ", "무지개"),
        "trail:fire" to t("Cola de Fuego", "Cauda de Fogo", "Queue de feu", "Coda di Fuoco", "Ateş Kuyruğu", "Ekor Api", "炎の尾", "불꼬리"),
        "trail:goldrain" to t("Lluvia de Oro", "Chuva de Ouro", "Pluie d'or", "Pioggia d'Oro", "Altın Yağmuru", "Hujan Emas", "金の雨", "황금비"),
        // worlds
        "world:park" to t("Parque Urbano", "Parque", "Parc urbain", "Parco", "Şehir Parkı", "Taman Kota", "街の公園", "도시 공원"),
        "world:winter" to t("País Nevado", "Inverno", "Pays d'hiver", "Terra d'Inverno", "Kış Diyarı", "Negeri Salju", "雪の国", "겨울 나라"),
        "world:beach" to t("Mares del Sur", "Mares do Sul", "Mers du Sud", "Mari del Sud", "Güney Denizi", "Laut Selatan", "南の海", "남쪽 바다"),
        "world:candy" to t("Dulcelandia", "Terra dos Doces", "Pays sucré", "Paese dei Dolci", "Şeker Diyarı", "Negeri Permen", "お菓子の国", "사탕 나라"),
        "world:mushroom" to t("Bosque de Setas", "Bosque Cogumelo", "Bois aux champis", "Bosco dei Funghi", "Mantar Ormanı", "Hutan Jamur", "きのこの森", "버섯 숲"),
        // pipes
        "pipe:green" to t("Clásico", "Clássico", "Classique", "Classico", "Klasik", "Klasik", "クラシック", "클래식"),
        "pipe:blue" to t("Azul Cielo", "Azul-céu", "Bleu ciel", "Azzurro", "Gök Mavisi", "Biru Langit", "空色", "하늘색"),
        "pipe:orange" to t("Naranja", "Laranja", "Orange", "Arancione", "Turuncu", "Oranye", "オレンジ", "주황"),
        "pipe:purple" to t("Morado", "Roxo", "Violet", "Viola", "Mor", "Ungu", "むらさき", "보라"),
        "pipe:wood" to t("Madera", "Madeira", "Bois", "Legno", "Ahşap", "Kayu", "木", "나무"),
        "pipe:stone" to t("Piedra", "Pedra", "Pierre", "Pietra", "Taş", "Batu", "石", "돌"),
        "pipe:candy" to t("Caramelo", "Bala", "Bonbon", "Caramella", "Şeker", "Permen", "キャンディ", "사탕"),
        "pipe:ice" to t("Hielo", "Gelo", "Glace", "Ghiaccio", "Buz", "Es", "氷", "얼음"),
        "pipe:lava" to t("Lava", "Lava", "Lave", "Lava", "Lav", "Lava", "マグマ", "용암"),
        "pipe:gold" to t("Oro", "Ouro", "Or", "Oro", "Altın", "Emas", "ゴールド", "황금"),
        // upgrades
        "upgrade:star" to t("Arcoíris", "Arco-íris", "Arc-en-ciel", "Arcobaleno", "Gökkuşağı", "Pelangi", "にじ", "무지개"),
        "upgrade:magnet" to t("Imán", "Ímã", "Aimant", "Calamita", "Mıknatıs", "Magnet", "磁石", "자석"),
        "upgrade:mini" to t("Mini Pájaro", "Mini Pássaro", "Mini oiseau", "Mini Uccello", "Mini Kuş", "Burung Mini", "ミニバード", "미니 버드"),
        "upgrade:luck" to t("Suerte", "Sortudo", "Veinard", "Fortunello", "Şanslı", "Hoki", "ラッキー", "행운"),
        "upgrade:coins" to t("Más Monedas", "Mais Moedas", "Bonus pièces", "Più Monete", "Altın Artışı", "Bonus Koin", "コインUP", "코인 부스트"),
        "upgradeDesc:star" to t("+1,5 s invencible por nivel", "+1,5 s invencível por nível", "+1,5 s invincible par niveau", "+1,5 s invincibile per livello", "Seviye başı +1,5 sn yenilmez", "+1,5 dtk kebal per level", "レベルごとに無敵+1.5秒", "레벨당 무적 +1.5초"),
        "upgradeDesc:magnet" to t("+3 s y más alcance por nivel", "+3 s e mais alcance por nível", "+3 s et portée accrue par niveau", "+3 s e più raggio per livello", "Seviye başı +3 sn, daha geniş alan", "+3 dtk & jangkauan luas per level", "レベルごとに+3秒・範囲拡大", "레벨당 +3초, 범위 증가"),
        "upgradeDesc:mini" to t("+3 s pequeño por nivel", "+3 s pequeno por nível", "+3 s en mini par niveau", "+3 s da piccolo per livello", "Seviye başı +3 sn minik", "+3 dtk mungil per level", "レベルごとにミニ+3秒", "레벨당 작아짐 +3초"),
        "upgradeDesc:luck" to t("Más potenciadores en pista", "Power-ups aparecem mais", "Les bonus apparaissent plus", "I power-up escono più spesso", "Güçlendiriciler daha sık çıkar", "Power-up lebih sering muncul", "パワーアップが出やすくなる", "파워업이 더 자주 등장"),
        "upgradeDesc:coins" to t("+20 % de monedas por nivel", "+20% de moedas por nível", "+20 % de pièces par niveau", "+20% di monete per livello", "Seviye başı +%20 altın", "+20% koin per level", "レベルごとにコイン+20%", "레벨당 코인 +20%"),
        // zones
        "zone:park" to t("Parque Urbano", "Parque", "Parc urbain", "Parco", "Şehir Parkı", "Taman Kota", "街の公園", "도시 공원"),
        "zone:autumn" to t("Bosque Otoñal", "Bosque de Outono", "Forêt d'automne", "Bosco d'Autunno", "Güz Ormanı", "Hutan Gugur", "秋の森", "가을 숲"),
        "zone:canyon" to t("Cañón", "Cânion", "Canyon", "Canyon", "Kanyon", "Ngarai", "渓谷", "협곡"),
        "zone:blossom" to t("Jardín en Flor", "Bosque Florido", "Bosquet fleuri", "Boschetto in Fiore", "Çiçek Korusu", "Taman Bunga", "花の森", "꽃동산"),
        // achievements
        "ach:score10" to t("Despegue", "Decolagem", "Décollage", "Decollo", "Kalkış", "Lepas Landas", "テイクオフ", "이륙"),
        "ach:score25" to t("Aprendiz de Vuelo", "Aluno Piloto", "Élève pilote", "Allievo Pilota", "Pilot Adayı", "Pilot Pemula", "見習いパイロット", "비행 연습생"),
        "ach:score50" to t("As del Cielo", "Ás do Céu", "As du ciel", "Asso del Cielo", "Gökyüzü Ası", "Jagoan Langit", "大空のエース", "하늘의 질주자"),
        "ach:score100" to t("Leyenda", "Lenda", "Légende", "Leggenda", "Efsane", "Legenda", "レジェンド", "전설"),
        "ach:zone4" to t("Trotamundos", "Viajante", "Globe-trotteur", "Giramondo", "Gezgin", "Penjelajah", "世界の旅人", "세계 여행가"),
        "ach:near10" to t("Al Límite", "Por um Fio", "Sur le fil", "Al Pelo", "Ucu Ucuna", "Tipis Sekali", "紙一重", "간발의 차"),
        "ach:chain5" to t("Adrenalina", "Adrenalina", "Sensations", "Brivido", "Adrenalin", "Pemburu Tegang", "スリル好き", "스릴 사냥꾼"),
        "ach:powers3" to t("Coleccionista Turbo", "Caça Power-ups", "Chasseur de bonus", "Cacciatore di Power", "Güç Avcısı", "Pemburu Power-up", "パワー収集家", "파워 수집가"),
        "ach:plants25" to t("Jardinero", "Jardineiro", "Jardinier", "Giardiniere", "Bahçıvan", "Tukang Kebun", "庭師", "정원사"),
        "ach:coins500" to t("Hucha", "Cofrinho", "Tirelire", "Salvadanaio", "Kumbara", "Celengan", "貯金箱", "돼지 저금통"),
        "ach:coins2000" to t("Tesorero", "Tesoureiro", "Trésorier", "Tesoriere", "Hazinedar", "Bendahara", "お宝番", "보물 관리인"),
        "ach:runs50" to t("Viajero Frecuente", "Voador Assíduo", "Grand voyageur", "Volatore Assiduo", "Sık Uçan", "Sering Terbang", "常連フライヤー", "단골 비행사"),
        "ach:streak7" to t("Cliente Fiel", "Freguês Fiel", "Habitué", "Cliente Fisso", "Müdavim", "Pelanggan Setia", "常連さん", "단골손님"),
        "ach:unlock5" to t("Coleccionista", "Colecionador", "Collectionneur", "Collezionista", "Koleksiyoncu", "Kolektor", "コレクター", "수집가"),
        "ach:rareToadstool" to t("Susurracactus", "Encantador de Cactos", "Dompteur de cactus", "Sussurra-cactus", "Kaktüs Ustası", "Pawang Kaktus", "サボテン使い", "선인장 조련사"),
        "ach:rareBasketball" to t("Incansable", "Incansável", "Increvable", "Instancabile", "Yorulmaz", "Tahan Banting", "鉄の翼", "지치지 않는 새"),
        "ach:rareFootball" to t("Nervios de Acero", "Nervos de Aço", "Nerfs d'acier", "Nervi d'Acciaio", "Çelik Sinirler", "Nyali Baja", "鋼の心臓", "강철 심장"),
        "ach:rareWater" to t("Maestro Turbo", "Mestre Power-up", "Pro des bonus", "Pro dei Power-up", "Güç Ustası", "Jago Power-up", "パワーの達人", "파워 달인"),
        "ach:rareLava" to t("Buscador de Oro", "Garimpeiro", "Chercheur d'or", "Cercatore d'Oro", "Altın Avcısı", "Pemburu Emas", "金鉱掘り", "금광꾼"),
        "ach:rareDiamond" to t("Sangre Fría", "Sangue Frio", "Sang-froid", "Sangue Freddo", "Soğukkanlı", "Berdarah Dingin", "クールの極み", "냉정 그 자체"),
        "ach:rareGalaxy" to t("Viajero Estelar", "Voador Estelar", "Pilote stellaire", "Volo Stellare", "Yıldız Uçucu", "Penerbang Bintang", "星の旅人", "별의 비행사"),
        // achievement texts
        "achDesc:score10" to t("10 puntos en un vuelo", "10 pontos em um voo", "10 points en un vol", "10 punti in un volo", "Tek uçuşta 10 puan", "10 poin dalam satu terbang", "1回の飛行で10点", "한 번의 비행에서 10점"),
        "achDesc:score25" to t("25 puntos en un vuelo", "25 pontos em um voo", "25 points en un vol", "25 punti in un volo", "Tek uçuşta 25 puan", "25 poin dalam satu terbang", "1回の飛行で25点", "한 번의 비행에서 25점"),
        "achDesc:score50" to t("50 puntos en un vuelo", "50 pontos em um voo", "50 points en un vol", "50 punti in un volo", "Tek uçuşta 50 puan", "50 poin dalam satu terbang", "1回の飛行で50点", "한 번의 비행에서 50점"),
        "achDesc:score100" to t("100 puntos en un vuelo", "100 pontos em um voo", "100 points en un vol", "100 punti in un volo", "Tek uçuşta 100 puan", "100 poin dalam satu terbang", "1回の飛行で100点", "한 번의 비행에서 100점"),
        "achDesc:zone4" to t("Llega al Jardín en Flor (zona 4)", "Chegue ao Bosque Florido (zona 4)", "Atteins le Bosquet fleuri (zone 4)", "Raggiungi il Boschetto in Fiore (zona 4)", "Çiçek Korusu'na ulaş (4. bölge)", "Capai Taman Bunga (zona 4)", "花の森（ゾーン4）に到達", "꽃동산(존 4)에 도달"),
        "achDesc:near10" to t("10 roces en total", "10 trizes no total", "10 frôlements au total", "10 sfioramenti in totale", "Toplam 10 kıl payı", "Total 10 kali nyaris", "ギリギリ通算10回", "아슬아슬 총 10회"),
        "achDesc:chain5" to t("5 roces seguidos", "5 trizes seguidos", "5 frôlements d'affilée", "5 sfioramenti di fila", "Art arda 5 kıl payı", "5 kali nyaris beruntun", "ギリギリ5回連続", "아슬아슬 5회 연속"),
        "achDesc:powers3" to t("3 potenciadores en un vuelo", "3 power-ups em um voo", "3 bonus en un seul vol", "3 power-up in un volo", "Tek uçuşta 3 güçlendirici", "3 power-up dalam satu terbang", "1回の飛行でパワーアップ3個", "한 번의 비행에서 파워업 3개"),
        "achDesc:plants25" to t("Esquiva 25 cactus", "Passe por 25 cactos", "Dépasse 25 cactus", "Supera 25 cactus", "25 kaktüsü geç", "Lewati 25 kaktus", "サボテンを25本通過", "선인장 25개 통과"),
        "achDesc:coins500" to t("Recoge 500 monedas", "Colete 500 moedas", "Ramasse 500 pièces", "Raccogli 500 monete", "500 altın topla", "Kumpulkan 500 koin", "コインを500枚集める", "코인 500개 모으기"),
        "achDesc:coins2000" to t("Recoge 2000 monedas", "Colete 2000 moedas", "Ramasse 2000 pièces", "Raccogli 2000 monete", "2000 altın topla", "Kumpulkan 2000 koin", "コインを2000枚集める", "코인 2000개 모으기"),
        "achDesc:runs50" to t("Juega 50 partidas", "Jogue 50 partidas", "Joue 50 parties", "Gioca 50 partite", "50 tur oyna", "Mainkan 50 ronde", "50回プレイする", "50판 플레이"),
        "achDesc:streak7" to t("Racha de regalos de 7 días", "7 dias seguidos de presente", "Série de cadeaux de 7 jours", "7 giorni di regali di fila", "7 günlük hediye serisi", "Hadiah beruntun 7 hari", "ギフトを7日連続", "선물 7일 연속"),
        "achDesc:unlock5" to t("Desbloquea 5 artículos", "Libere 5 itens da loja", "Débloque 5 articles", "Sblocca 5 articoli", "Mağazadan 5 eşya aç", "Buka 5 item toko", "ショップで5個解放", "상점 아이템 5개 해제"),
        "achDesc:rareToadstool" to t("Esquiva 150 cactus", "Passe por 150 cactos", "Dépasse 150 cactus", "Supera 150 cactus", "150 kaktüsü geç", "Lewati 150 kaktus", "サボテンを150本通過", "선인장 150개 통과"),
        "achDesc:rareBasketball" to t("Juega 200 partidas", "Jogue 200 partidas", "Joue 200 parties", "Gioca 200 partite", "200 tur oyna", "Mainkan 200 ronde", "200回プレイする", "200판 플레이"),
        "achDesc:rareFootball" to t("100 roces en total", "100 trizes no total", "100 frôlements au total", "100 sfioramenti in totale", "Toplam 100 kıl payı", "Total 100 kali nyaris", "ギリギリ通算100回", "아슬아슬 총 100회"),
        "achDesc:rareWater" to t("5 potenciadores en un vuelo", "5 power-ups em um voo", "5 bonus en un seul vol", "5 power-up in un volo", "Tek uçuşta 5 güçlendirici", "5 power-up dalam satu terbang", "1回の飛行でパワーアップ5個", "한 번의 비행에서 파워업 5개"),
        "achDesc:rareLava" to t("Recoge 10.000 monedas", "Colete 10.000 moedas", "Ramasse 10 000 pièces", "Raccogli 10.000 monete", "10.000 altın topla", "Kumpulkan 10.000 koin", "コインを10,000枚集める", "코인 10,000개 모으기"),
        "achDesc:rareDiamond" to t("10 roces seguidos", "10 trizes seguidos", "10 frôlements d'affilée", "10 sfioramenti di fila", "Art arda 10 kıl payı", "10 kali nyaris beruntun", "ギリギリ10回連続", "아슬아슬 10회 연속"),
        "achDesc:rareGalaxy" to t("200 puntos en un vuelo", "200 pontos em um voo", "200 points en un vol", "200 punti in un volo", "Tek uçuşta 200 puan", "200 poin dalam satu terbang", "1回の飛行で200点", "한 번의 비행에서 200점"),
        // missions
        "mission:coins" to t("Recoge {n} monedas", "Colete {n} moedas", "Ramasse {n} pièces", "Raccogli {n} monete", "{n} altın topla", "Kumpulkan {n} koin", "コインを{n}枚集める", "코인 {n}개 모으기"),
        "mission:score" to t("Logra {n} puntos en un vuelo", "Faça {n} pontos em um voo", "Marque {n} points en un vol", "Fai {n} punti in un volo", "Tek uçuşta {n} puan yap", "Raih {n} poin sekali terbang", "1回の飛行で{n}点", "한 번의 비행에서 {n}점"),
        "mission:rows" to t("Pasa {n} tubos", "Passe por {n} canos", "Franchis {n} tuyaux", "Supera {n} tubi", "{n} borudan geç", "Lewati {n} pipa", "土管を{n}本くぐる", "파이프 {n}개 통과"),
        "mission:powers" to t("Coge {n} potenciadores", "Pegue {n} power-ups", "Attrape {n} bonus", "Prendi {n} power-up", "{n} güçlendirici kap", "Ambil {n} power-up", "パワーアップを{n}個取る", "파워업 {n}개 획득"),
        "mission:runs" to t("Juega {n} partidas", "Jogue {n} partidas", "Joue {n} parties", "Gioca {n} partite", "{n} tur oyna", "Mainkan {n} ronde", "{n}回プレイする", "{n}판 플레이"),
        "mission:plants" to t("Esquiva {n} cactus", "Passe por {n} cactos", "Dépasse {n} cactus", "Supera {n} cactus", "{n} kaktüsü geç", "Lewati {n} kaktus", "サボテンを{n}本通過", "선인장 {n}개 통과"),
        "mission:moving" to t("Cruza {n} huecos móviles", "Passe {n} vãos móveis", "Franchis {n} passages mobiles", "Supera {n} varchi mobili", "{n} hareketli boşluktan geç", "Lewati {n} celah bergerak", "動くすき間を{n}回通過", "움직이는 틈 {n}개 통과"),
        "mission:star" to t("Pasa {n} filas como arcoíris", "Passe {n} fileiras de arco-íris", "Passe {n} rangées en arc-en-ciel", "Passa {n} file da arcobaleno", "Gökkuşağıyla {n} sıra geç", "Lewati {n} baris saat pelangi", "にじ状態で{n}列通過", "무지개 상태로 {n}줄 통과"),
    )
}
