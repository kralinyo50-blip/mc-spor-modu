# Sürüm Notları / Changelog

## 2.0.0 — Voleybol, Maç Günü Animasyonları ve Maskotlar (28 Kasım 2026)

### 🇹🇷 Türkçe

#### 🏐 Yeni spor: Voleybol (tamamen yeni motor)
- Kurulum ekranındaki spor düğmesi artık **Futbol → Basketbol → Voleybol** arasında döner.
- **Yeni saha kurucu:** ahşap zemin, beyaz çizgiler (sideline, baseline, orta çizgi, hücum çizgisi), ortada **2 blok yüksekliğinde katı file** ve iki uçta direk. Dekorasyon hattı (tribün, floodlight, skor tabelası…) diğer sporlarla paylaşılır.
- **Yeni `VOLLEYBALL_NET` bloğu** (craft + loot tablosu) ve **Voleybol Topu** eşyası (yeni `BallType.VOLLEYBALL`: daha hafif, daha uzun havada kalan fizik).
- **Sunucu otoriter kural motoru:**
  - **Yan skor (side-out):** top kendi sahanda düşerse sayı rakibe; rakip sahada düşerse sana.
  - **3 dokunuş limiti:** üst üste 4. dokunuş faul, sayı rakibe.
  - **File teması:** top fileyi geçemeyip çarptırsa (yan yüzey veya üst kenar) sayı rakibe; servis filede kalırsa servis karşı tarafın.
  - **Out:** çizgi dışına düşen topta son dokunan tarafın rakibi sayı alır.
  - **Servis rotasyonu:** sayıyı alan taraf servisi atar; yan değişiminde (side-out) servis sırası bir pozisyon döner — gerçek voleybol kuralları gibi.
  - **Servis beklemesi:** top baseline'da park eder, atan oyuncu (bot veya insan) vurana kadar diğerleri bölgede bekler; insan slot servisi unutursa kilit zaman aşımında bot devralır.
- Kaleci **voleybolda devre dışı**: kadroda kaleci slotu yok, kurulum ekranında kaleci düğmeleri gizlenir; kaydırma tackle ve serbest vuruş sahneleri voleybolda çalışmaz.
- Rehber kitabına **Voleybol sayfası** eklendi (TR/EN).

#### 🤖 Yapay zekâ iyileştirmeleri
- **Voleybol beyini:** her takım kendi yarısında **bölgesel diziliş** (file önü + arka sıra, kadro boyutuna göre ölçeklenir), top kendi tarafına gelince en yakın bot koşar, file aşırı uzanma yok.
- **Servis zekâsı:** belirlenen servis atan bot topa koşar ve derin-korner hedefler; servis beklerken sadece o dokunur.
- **Zorluk artık voleybolda da yetenek değiştiriyor:** EASY botlar geniş sapanlarla kaçırır ve **bazen topa yanlış vurur** (yeni savruklama davranışı), HARD botlar derin kornerlere ve dar açılarla oynar.
- Futbol pas koridoru (rakip koridorda asla pas), bölgesel baskı ve kaleci çıkış/dağıtım davranışları mevcut temelde korunur; EASY savruklama davranışı futbola da eklendi.

#### 🎬 Maç günü animasyonları
- **Gol sevinci:** golü atan takımın bütün botları **zıplayıp yumruk sallayan kutlama** pozuna girer (sinerkronize senkronize veri, sunucu otoriter).
- **Foul / kart reaksiyonu:** kart gören bot **omuzları düşük, başı eğik** "yenilmiş" pozuna girer; voleybolda sayı kaybeden taraf aynı reaksiyonu alır.
- **Maç öncesi yürüyüş (walkout):** yeni maç başlarken kadrolar saha kenarında sıraya dizilir, **saat donar** ve takımlar formationsuna yürüyerek girer; hakem ortada bekler.
- Kaleci dalış animasyonu mevcut temelde korunur.

#### 🎉 Yeni maskot entity'si
- **`MascotEntity`**: her iki takımın tribününün önünde **kendi renginde maskot** durur, zaman zaman zıplar ve kalabalığa el sallar; hasar almaz, kaybolmaz, saha kurulunca/maç hazırlanınca otomatik spawn olur (yeniden kurulumda üst üste yığılmaz).
- Yeni `mascot_red` / `mascot_blue64x64 oyuncu-formatı dokular** (ücretli ekipman görünümü, yüz ifadesi), `HumanoidModel` meshi ile render edilir.
- Yeni envanter girdileri: **Voleybol Topu**, **Voleybol Files** (+ craft tarifleri).

#### 🔧 Sistem
- Ağ protokolü **10**'a yükseltildi (voleybol + animasyon + maskot uyum kapısı); 1.3.0 istemcileriyle bilinçli uyumsuzluk.
- Voleybol servis/rotasyon durumu ve walkout **NBT'ye kaydedilir** — dünya yeniden yüklenince maç tam kaldığı yerden sürer.
- Sürüm **2.0.0**.

#### 🛠️ Geliştirici araçları
- `tools/generate_textures.py` yeni dokularla güncellendi: `item_volleyball()`, `entity_volleyball()`, `volleyball_net_texture()` ve `mascot(name, kit, accent)` (64x64 oyuncu formatı maskot ciltleri).

#### ⚠️ Bilinenler
- Bu ortamda Java derlemesi yapılamadı (JDK yok); tüm kod 1.20.1 / Forge 47 API'sine göre elle doğrulandı, nihai doğrulama `JAR-YAP.bat` derlemesidir.
- Voleybol sahası mevcut stadyum ölçülerini kullanır; dar sahalarda (seviye 1-2) file kısa kalır, dekorasyonla sorun çıkarmaz.

---

### 🇬🇧 English

#### 🏐 New sport: Volleyball (built from scratch)
- The setup screen's sport button now cycles **Soccer → Basketball → Volleyball**.
- **New court builder:** pale wooden floor, white markings (sidelines, baselines, centre line, attack lines), a **solid 2-block net** across the middle with end posts. The decoration pipeline (stands, floodlights, scoreboard…) is shared with the other sports.
- **New `VOLLEYBALL_NET` block** (craft + loot table) and a **Volleyball** item with a new `BallType.VOLLEYBALL` physics profile (lighter, floatier).
- **Server-authoritative rules engine:**
  - **Side-out scoring:** ball lands on your side → point to the opponent; lands on theirs → point to you.
  - **3-touch limit:** a fourth consecutive touch is a fault.
  - **Net faults:** the ball hitting the net (side face or top edge) loses the rally; a serve into the net hands the point to the receiver.
  - **Out balls:** when a ball lands out, the side that did NOT touch it last wins the point.
  - **Serve rotation:** the point winner serves next, and every side-out advances the server one rotation position — real volleyball rules.
  - **Serve phase:** the ball parks on the baseline until the designated server (bot or human) strikes it; everyone else holds their zone, and a bot takes over after a timeout if a human slot never serves.
- Goalkeepers are **disabled for volleyball**: no keeper slot, keeper join buttons hidden on the setup screen; slide tackles and free-kick scenes never fire.
- A **Volleyball page** added to the guide book (TR/EN).

#### 🤖 AI upgrades
- **Volleyball brain:** each side holds a **zonal court position** (front player at the net plus a back row, scaled to team size); the nearest bot chases once the ball crosses to their side, and nobody reaches across the net.
- **Serve intelligence:** the designated server sprints to the parked ball and aims deep corners; only they may touch it while the lock holds.
- **Difficulty now changes skill in volleyball too:** EASY bots spray wide and occasionally **mishandle the ball** (new fluff-touch behaviour), HARD bots drill the deep corners with tight angles.
- Football pass corridors (never pass into an opponent lane), zonal pressing and keeper rush/distribution are preserved from the base; the EASY mishit behaviour also applies to football.

#### 🎬 Matchday animations
- **Goal celebration:** every bot on the scoring side breaks into a **jump-and-pump celebration** (synched data, server-authoritative).
- **Foul/card reaction:** a carded bot slumps into the **head-down dejected** pose; the volleyball side that loses a point reacts the same way.
- **Pre-match walkout:** on a fresh match the squads queue at the sideline, the **clock freezes**, and both teams march into their formation while the referee waits at the centre.
- The existing keeper dive animation is retained.

#### 🎉 New mascot entity
- **`MascotEntity`:** a team-coloured mascot stands in front of each goal-end stand, **hops occasionally** and waves at the crowd; it is invulnerable, never lost, and is spawned automatically when the field is built / the match is prepared (rebuilds never stack duplicates).
- New **`mascot_red` / `mascot_blue` 64×64 player-format textures** rendered on the vanilla humanoid mesh.
- New inventory entries: **Volleyball** and **Volleyball Net** (+ crafting recipes).

#### 🔧 System
- Network protocol bumped to **10** (volleyball + animation + mascot compatibility gate); intentionally incompatible with 1.3.0 clients.
- Volleyball serve/rotation state and the walkout are **persisted to NBT** — reloading the world resumes the match exactly where it stopped.
- Version is now **2.0.0**.

#### 🛠️ Developer tools
- `tools/generate_textures.py` extended with `item_volleyball()`, `entity_volleyball()`, `volleyball_net_texture()` and `mascot(name, kit, accent)` (64×64 player-format mascot skins).

#### ⚠️ Known limitations
- No Java compiler is available in this environment (no JDK); all code was verified by hand against the 1.20.1 / Forge 47 API — final validation is a `JAR-YAP.bat` build.
- The volleyball court reuses the stadium's field sizes; on the smallest tiers (levels 1–2) the net spans a shorter width, with no decoration conflicts.

---

## 1.3.0 — Stadyum Görsel Yenilemesi (1 Kasım 2026)

### 🇹🇷 Türkçe

#### 🪧 Reklam panosu yeniden yapıldı
- Pano artık **çift yüzlü**: aynı yazı iki taraftan da okunuyor, sahaya hangi yönden bakarsan bak görünür.
- **Panoya 48 karaktere kadar yazı yazılır; sığmayan yazı LED tabela gibi kayar.** Kısa slogan ortada durur, uzun metin duraklayıp sağdan sola akar — yazı hiçbir zaman çerçevenin dışına taşmaz.
- Yazı **tam parlaklıkta** çizilir: gece ve gölgede de net okunur.
- Yeni 3B model: ayaklı kaide, iki taşıyıcı bacak, alüminyum çerçeve ve ayrı LED ekran dokusu.
- Düzenleme ekranı yenilendi: canlı **karakter sayacı**, "Temizle" düğmesi, ipucu satırı ve yazma yetkisi olmayan oyuncular için net uyarı.
- Sunucu doğrulaması sıkılaştırıldı: yetki seviyesi 2 + **panonun 8 blok yakınında olma** şartı; uzaktan paket gönderen istemci yok sayılır.

#### 🏟️ Skor tabelası yeniden yapıldı
- Tabela artık **yönlü**: yerleştirirken baktığın yöne dönüyor ve otomatik kurulan stadyumda tribünün üstüne, **sahaya bakan** şekilde monte ediliyor. Önceden gökyüzüne dönük kaldığı için boş görünüyordu.
- Ekran düzeni baştan yazıldı: **takım adları kulüp renklerinde**, ortada büyük **skor**, altta **maç saati ve durum**. Uzun takım adları panelden taşmasın diye otomatik küçültülür.
- Maç yokken boş panel yerine **"MC SPORT — Maç başlaması bekleniyor"** bekleme ekranı görünür.
- Tam parlaklıkta çizim: kapalı arenada, çatı altında ve gece de okunur.
- Yeni 3B model: ağır metal çerçeve, direk ayağı ve ayrı ekran dokusu.

#### 🏆 Şampiyonluk kupası 3B oldu
- Düz kupa kutusu gitti; yerine **gerçek 3B kupa heykeli** geldi: mermer kaide, altın basamaklı taban, ince gövde, topuz, kademeli kase, geniş ağız ve **iki yan kulp**.
- Altın dokusu ışık yansıtan dikey gradyan + parlama çizgisiyle, kaide dokusu damarlı mermerle yeniden çizildi.
- Vuruş kutusu modelle uyumlu (kaideden kaseye kadar), yürüme engeli yalnızca kaidede: kupaya yürüyerek geçilebilir, görünmez duvar yok.

#### 🔧 Düzeltmeler ve sistem
- **Kupa ve reklam panosunun craft tarifi eklendi**; kupa, koltuklar ve stadyum bloklarının **kırınca düşme (loot) tabloları** eksikti, tamamlandı — artık kırılan blok eşyasını veriyor.
- Ağ protokolü **9**'a yükseltildi; 1.2.0 istemcileriyle uyumsuz (istemeden yanlış veri akışını engellemek için bilinçli).
- Eski dünyalar korunur: skor tabelası yön bilgisi olmayan eski blok durumları varsayılan yöne düşer.

#### 🛠️ Geliştirici araçları
- `tools/preview_models.py` eklendi: blok modellerini oyunu açmadan izometrik olarak önizler (`docs/model_preview.png`), geometri hatalarını JAR derlemeden önce yakalamak için.
- Doku üreticisi (`tools/generate_textures.py`) yeni paneller için `panel_frame()` / `led_screen()` / `trophy()` fonksiyonlarıyla güncellendi; dokular hâlâ deterministik olarak betikten üretiliyor.

#### ⚠️ Bilinenler
- Kumanda/parlaklık doğrulaması bu ortamda yapılamadı; render'lar 1.20.1 API'sine göre yazıldı, nihai doğrulama `JAR-YAP.bat` derlemesi ve oyun içi testtir.
- Model önizlemeleri repoda `docs/` altında değil, yerel olarak üretildi; oyun içi görünüm gerçek render ile teyit edilmelidir.

---

### 🇬🇧 English

#### 🪧 Advertising board rebuilt
- The board is now **double-sided**: the same message reads from both faces, so it is visible from anywhere around the pitch.
- **Up to 48 characters per board, and text that does not fit scrolls like a real LED board.** Short slogans sit centred; long lines pause, then glide right to left — the message never spills outside the frame.
- Text is drawn **full-bright**, so it stays readable at night and in shadow.
- New 3D model: standing plinth, two support legs, aluminium frame and a separate LED screen texture.
- Reworked editor screen: live **character counter**, "Clear" button, hint line and a clear warning for players without edit rights.
- Stricter server validation: permission level 2 **and** the player must stand within 8 blocks of the board; packets sent from further away are ignored.

#### 🏟️ Scoreboard rebuilt
- The scoreboard is now **directional**: it faces the way you place it, and the auto-built stadium mounts it above the stand **facing the pitch**. Previously it stayed pointed at the sky and looked empty.
- New layout: **team names in club kit colours**, a large **score** in the middle, and the **match clock and state** underneath. Long club names are auto-shrunk so they always fit.
- With no match running the panel shows a **"MC SPORT — waiting for kick-off"** standby card instead of a blank face.
- Full-bright rendering: readable under the stadium roof and at night.
- New 3D model: heavy metal frame, support mast and a separate screen texture.

#### 🏆 Championship trophy is now 3D
- The flat cube is gone; in its place is a **real 3D trophy statue**: marble plinth, stepped gold base, slim stem, knop, tapered bowl, flared rim and **two side handles**.
- New gold texture (vertical gradient plus a specular streak) and a veined marble base.
- The selection box matches the model from plinth to rim, while only the plinth blocks movement — no invisible walls, you can walk through the cup.

#### 🔧 Fixes and internals
- **Added crafting recipes for the trophy and the advertising board**, and the missing **loot tables** for the trophy, the seats and the stadium blocks — breaking them now returns the item.
- Network protocol bumped to **9** (deliberately incompatible with 1.2.0 clients to avoid mixed-traffic bugs).
- Existing worlds stay loadable: pre-1.3 scoreboard states without a facing fall back to the default direction.

#### 🛠️ Developer tooling
- Added `tools/preview_models.py`, which renders the block models isometrically without launching the game (`docs/model_preview.png`) so geometry mistakes are caught before building a JAR.
- The texture generator (`tools/generate_textures.py`) gained `panel_frame()`, `led_screen()` and `trophy()`; all textures are still produced deterministically by the script.

#### ⚠️ Known limitations
- No in-game verification was possible in this environment; the renderers are written against the 1.20.1 API and the final check is the `JAR-YAP.bat` build plus an in-game look.
- Model previews were generated locally and are not shipped; the real in-game appearance must be confirmed in game.

---

## 1.2.0 — Dev Eğlence Güncellemesi / Big Fun Update (28 Ekim 2026)

### 🇹🇷 Türkçe

#### 🎉 Eğlence Paketi
Kurulumdan seçilen, maç boyunca sabit beş mod:
- **Kapalı** — standart kurallar
- **Düşük Yerçekimi** — top daha yavaş düşer, daha yükseğe zıplar (yerçekimi ×0.45)
- **Büyük Top** — top %60 büyür, çarpışma kutusu da büyür
- **Süper Şut** — tüm vuruşlar %60 daha güçlü (oyuncu şutu, bot pas/şut, basket atışı)
- **Parti Modu** — ~30 saniyede bir 15 saniyelik sürpriz olaylar (düşük yerçekimi / süper şut / bot hız patlaması), sohbette duyurulur

#### 😴 Bot Yorgunluğu
- Kurulumdan aç/kapa; maç uzadıkça botlar en fazla %35 yavaşlar
- Sonradan giren yedekler sıfır yorgunlukla başlar
- Hakemler etkilenmez

#### 🪧 Reklam Panosu (ilk sürüm)
- Yönlü blok, sağ tıkla metin ekranı, 48 karakter, op-2 doğrulamalı C2S paketi

#### 🔧 Teknik
- Ağ protokolü 8; eğlence modu ve yorgunluk ayarı senkronize edilir

### 🇬🇧 English

#### 🎉 Fun Pack
Five match-wide modes chosen in the setup screen:
- **Off** — standard rules
- **Low Gravity** — the ball falls slower and bounces higher (gravity ×0.45)
- **Big Ball** — the ball grows by 60%, collision box included
- **Super Shot** — every kick is 60% stronger (player shots, bot passes and shots)
- **Party Mode** — 15-second surprise events roughly every 30 seconds, announced in chat

#### 😴 Bot Fatigue
- Toggle in the setup screen; bots slow down by up to 35% as the match goes on
- Substitutes start with zero fatigue
- Referees are unaffected

#### 🪧 Advertising Board (first version)
- Directional block, right-click text screen, 48 characters, operator-gated C2S packet

#### 🔧 Internals
- Network protocol 8; fun mode and fatigue settings are synced
