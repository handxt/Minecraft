# cShop

Shop GUI berbasis kategori untuk Paper 26.3. cShop memungkinkan toko multi-kategori, beli/jual lewat klik, dan currency fleksibel lewat Vault serta ExcellentEconomy. Plugin ini dikembangkan bertahap agar makin mirip ShopGUI+, dengan prioritas pada transaksi yang aman.

> Status: 2026-12-25 — v1.0.0. Build `./mvnw clean package` hijau dengan 2 unit test. Fitur `/sellhand`, `/sell`, dan GUI jual sudah ada; uji server Paper/ExcellentEconomy di Paper 26.3 belum dilakukan.

> Catatan ExcellentEconomy: ExcellentEconomy 2.8.0 secara resmi mendukung Paper 1.21.8 sampai 26.1.2, bukan 26.3. Kalau Anda memakai Paper 26.3, verifikasi EE 2.8.0 berjalan di console dan uji transaksi `coins`. Kalau EE bermasalah, pilih salah satu: pakai EE versi yang mendukung 26.3, turunkan Paper ke 26.1.2, atau pakai Vault-only satu currency. cShop tetap bisa diload tanpa EE (`softdepend`), tetapi Vault wajib.

## Fitur saat ini

- Menu utama dan banyak kategori, dengan ikon, nama, lore, ukuran GUI, dan slot GUI kategori yang dikonfigurasi.
- Default kategori `food.yml` tersedia di plugin, dengan dua halaman dan tombol navigasi.
- Kategori bisa punya beberapa halaman; `previous` hanya halaman 2+, `back` hanya halaman 1, dan `next` tidak di halaman terakhir. Item mendukung lore custom.
- Beli/jual item berdasarkan material dan slot, dengan harga per 1 item.
- Quick action klik kiri/kanan di menu kategori ditunda dulu; nanti dialihkan ke GUI pembelian sesuai jumlah. Beli/jual tetap lewat command dan chest `/sell`.
- `/sellhand` menjual seluruh stack item di main hand.
- `/sell [item] [jumlah]` menjual item tertentu; jumlah default 1. `/sell hand` menjual main hand, `/sell handall` menjual main hand + offhand, dan `/sell all` menjual main hand, semua inventory, dan offhand (tanpa armor). `/sell` tanpa argumen membuka chest jual.
- Item dipindahkan dengan drag/klik chest normal; menutup GUI menjual item jual dan mengembalikan item non-jual ke slot kosong hotbar/inventory (slot 0–35), bukan armor/offhand. Kalau tidak ada slot kosong, item non-jual di-drop di lokasi player dan GUI tidak ditampilkan lagi. Tidak ada tombol atau aturan klik khusus.
- Harga item duplikat di beberapa kategori disamakan ke harga kategori pertama, termasuk harga beli dan jual.
- Currency per kategori dan per item, dengan fallback ke `default-currency`.
- Integrasi Vault untuk currency primary, dan ExcellentEconomy API untuk currency non-primary seperti `coins`.
- Pengecekan return value transaksi: rollback/refund beli dan restoration item saat jual gagal.
- Snapshot inventory untuk membatalkan perubahan bila penambahan item atau deposit gagal.
- Cooldown klik 250 ms dan drag GUI dibatalkan.
- Validasi dasar config: material, slot, ukuran GUI, harga, dan slot duplikat dengan warning di console.

## Batasan penting

- GUI jual adalah chest 6 baris tanpa tombol/panel jumlah; tidak ada preview total. Beli/jual lewat GUI kategori masih 1/64.
- Item non-jual yang ada di chest jual dikembalikan ke inventory (slot kosong pertama) saat GUI ditutup. Kalau tidak ada slot kosong, item di-drop di lokasi player dan GUI tidak ditampilkan lagi; item drop bisa diambil ulang/diambil orang lain.
- `/sellhand` hanya main hand, bukan offhand. `/sell [item]` dan `/sell handall` membaca inventory player dan bisa menyentuh armor/offhand sesuai scope, tapi tidak ender chest. `/sell all` hanya main hand, semua inventory, dan offhand; tidak armor. `/sell all` luas dan tanpa konfirmasi.
- Penjualan masih memakai identitas material/plain; nama, lore, dan enchantment tidak dipakai sebagai validasi, jadi item meta berbeda bisa ikut dianggap sama atau tidak terdeteksi. Validasi identitas eksplisit belum ada.
- Item di GUI dibuat sebagai item material biasa; config mendukung override nama dan lore per item, bukan enchantment/custom model data.
- Harga duplikat disamakan saat load ke harga kategori pertama. File `Shops/category/*.yml` tidak ditulis ulang; kalau admin mengedit harga lama, hasil setelah reload bisa berubah lagi sesuai urutan kategori.
- Belum ada per-item permission, price modifier, jenis item khusus, API/event, dan versi config/migrasi.
- Beli dan jual memakai currency yang sama untuk item. Pemisahan `buy-currency`/`sell-currency` belum ada.
- Perubahan `default-currency` atau `vault-currency-id` sebaiknya restart, bukan hanya `/shop reload`.

## Requirements

- Paper 26.3 (target development) dan Java 25.
- Vault dan provider ekonomi (misalnya ExcellentEconomy 2.8.0 atau versi lain yang kompatibel).
- Untuk build: JDK 25 dan Maven Wrapper 3.9.16. Build juga memerlukan koneksi internet untuk mengunduh dependency pertama kali.

## Instalasi

1. Build plugin (lihat bagian Build) atau gunakan jar siap pakai dari `target/cShop-<version>-des<ddHHMM>.jar`.
2. Pasang Vault dan plugin ekonomi di server Paper 26.3. Aktifkan ExcellentEconomy bila Anda ingin memakai currency selain primary Vault.
3. Letakkan jar hasil build (bukan `cShop.jar` lama) di folder `plugins/` server, lalu restart server.
4. Pada first run, cShop membuat:
   - `plugins/cShop/config.yml`
   - `plugins/cShop/Shops/config.yml`
   - `plugins/cShop/Shops/category/Example_block.yml`
   - `plugins/cShop/Shops/category/food.yml`
5. Edit file konfigurasi tersebut. `saveIfMissing` hanya menyalin default bila file belum ada; file yang sudah ada tidak ditimpa.
6. Muat ulang dengan `/shop reload` sebagai admin, atau restart server. Perubahan currency provider sebaiknya restart.
7. Uji dengan `/shop`.

Backup `plugins/cShop/` sebelum menghapus/mengganti konfigurasi, terutama jika ingin mengembalikan default dari versi baru.

## Command dan permission

| Command | Fungsi | Permission |
|---|---|---|
| `/shop` atau `/cshop` | Buka menu utama | `cshop.use` (default: true untuk player) |
| `/sellhand` | Jual seluruh stack item di main hand | `cshop.use` |
| `/sell hand` | Jual seluruh stack main hand | `cshop.use` |
| `/sell handall` | Jual item jual di main hand + offhand | `cshop.use` |
| `/sell all` | Jual main hand, semua inventory, dan offhand, tanpa armor; tanpa konfirmasi | `cshop.use` |
| `/sell [item] [jumlah]` | Jual item tertentu; jumlah default 1 | `cshop.use` |
| `/sell` | Buka chest jual 6 baris; taruh item di dalam, lalu tutup untuk menjual. Item non-jual dikembalikan ke inventory atau di-drop kalau tidak ada slot kosong | `cshop.use` |
| `/shop reload` | Muat ulang `config.yml` dan file `Shops/` | `cshop.admin` (default: op) |

- Command untuk console hanya menampilkan pesan "command ini hanya untuk player"; buka GUI dari player.
- Tab completion: `/shop` atau `/cshop` untuk admin menampilkan `reload`; `/sell` hanya menampilkan `hand`, `handall`, dan `all`. `/sell` tidak menampilkan item atau `reload`; `/sellhand` tidak punya suggestion.
- `/shop reload` membaca ulang `config.yml` dan file `Shops/`, tetapi tidak membangun ulang provider currency. Jika Anda mengubah `default-currency` atau `vault-currency-id`, restart server. `click-cooldown-ms` juga dibaca saat plugin aktif, sehingga ubah dan restart untuk mengambil efeknya.
- Perubahan permission biasanya perlu reload/restart server sesuai kebijakan server.

## Konfigurasi

Semua file berada di `plugins/cShop/` setelah first run.

### `config.yml`

| Key | Default | Fungsi |
|---|---|---|
| `prefix` | `&8[&6cShop&8] ` | Prefix pesan plugin |
| `default-currency` | `money` | Currency fallback untuk item/kategori yang tidak mendefinisikan `currency` |
| `vault-currency-id` | `money` | ID currency yang dipakai Vault sebagai primary. Harus sesuai currency di Vault |
| `click-cooldown-ms` | `250` | Jeda antar klik di GUI; `0` mematikan cooldown |
| `back-button.material` | `ARROW` | Material tombol kembali |
| `back-button.name` | `&cKembali` | Nama tombol kembali |
| `back-button.slot-in-last-row` | `4` | Slot di baris terakhir (0–8) |
| `filler.material` | `GRAY_STAINED_GLASS_PANE` | Material pembatas menu utama; kosongkan untuk mematikan |
| `filler.name` | ` ` | Nama item pembatas |
| `lore.buy` | `&aBeli: &f{price}` | Lore harga beli; `{price}` diisi format currency |
| `lore.sell` | `&cJual: &f{price}` | Lore harga jual; `{price}` diisi format currency |
| `lore.cannot-buy` | `&7Tidak bisa dibeli` | Lore saat beli nonaktif |
| `lore.cannot-sell` | `&7Tidak bisa dijual` | Lore saat jual nonaktif |
| `lore.hint-buy` | '' | Hint quick action beli; dikosongkan karena klik kiri/kanan di menu kategori ditunda |
| `lore.hint-sell` | '' | Hint quick action jual; dikosongkan karena klik kiri/kanan di menu kategori ditunda |

`messages` memuat pesan transaksi. Placeholder yang tersedia: `{count}`, `{amount}`, `{item}`, `{price}`, `{currency}`. Prefix ditambahkan otomatis.

Catatan: `saveDefaultConfig` hanya menyalin default bila `config.yml` belum ada. Kalau Anda memakai config lama, tambahkan kunci `messages` baru tersebut (atau ganti `config.yml`); kunci yang hilang akan memunculkan nama kunci sebagai pesan.

Kunci messages:

- `no-permission`, `only-player`, `reloaded` (`{count}`), `bought` (`{amount}`, `{item}`, `{price}`), `not-enough-money` (`{price}`), `inventory-full`, `not-enough-items` (`{item}`), `not-for-sale`, `not-for-sell`, `currency-unavailable` (`{currency}`), `transaction-failed`, `sell-usage`, `sell-hand-empty`, `sell-item-not-found`, `sell-insufficient` (`{amount}`, `{available}`, `{item}`), `sell-amount-invalid`, `sell-nothing`, `sell-refund-failed`, `page-nav-unavailable`, `sell-gui-open`, `sell-gui-partial`.

### `Shops/config.yml`

File ini menentukan menu utama dan kategori:

```yaml
title: '&8&lShop'
rows: 6

categories:
  block:
    gui-slot: 27
    file: 'category/Example_block.yml'
```

- `title` dan `rows` (1–6) menentukan menu utama.
- `categories.<id>.gui-slot` adalah posisi ikon kategori di menu utama (0–53 untuk 6 baris).
- `categories.<id>.file` adalah path relatif ke folder `Shops/`.
- Hindari `gui-slot` duplikat atau di luar batas; kode belum memvalidasi duplikat `gui-slot`, dan ikon di luar batas akan dilewati.

### File kategori

Contoh `Shops/category/Example_block.yml`:

```yaml
name: '&aBlocks'
icon: GRASS_BLOCK
lore:
  - '&7Semua jenis block bangunan'
  - ''
  - '&eKlik untuk membuka'

title: '&8Shop &7» &aBlocks'
rows: 6
# currency: 'money'

pages:
  page1:
    title: '&8Page 1'
    rows: 6
    items:
      stone:
        material: STONE
        slot: 10
        buy: 10
        sell: 2
        lore:
          - '&7Barang dasar'
          - '&8Klik untuk membeli/menjual'
  page2:
    title: '&8Page 2'
    rows: 6
    items:
      cobblestone:
        material: COBBLESTONE
        slot: 10
        buy: 6
        sell: 1

button:
  previous_button:
    slot: 45
    display_name: '&aPrevious'
    lore:
      - '&7Halaman sebelumnya'
    item: PAPER
  back_button:
    slot: 49
    display_name: '&bBack'
    lore:
      - '&7Kembali ke menu utama'
    item: ARROW
  next_button:
    slot: 53
    display_name: '&aNext'
    lore:
      - '&7Halaman berikutnya'
    item: PAPER
```

Kalau tidak memakai `pages`, `items` di root adalah satu halaman. Kalau `pages` ada, `items` root diabaikan dan urutan halaman mengikuti key `pages`.

Field item:

| Field | Wajib | Fungsi |
|---|---|---|
| `material` | Ya | Material Minecraft; harus valid dan merupakan item |
| `slot` | Ya | Slot di GUI halaman (0–53 untuk 6 baris); harus unik dalam halaman |
| `buy` | Ya | Harga beli per 1 item; `0` = gratis, `-1` = nonaktif; nilai di bawah `-1` diabaikan dengan warning |
| `sell` | Ya | Harga jual per 1 item; `0` = gratis, `-1` = nonaktif; nilai di bawah `-1` diabaikan dengan warning |
| `currency` | Tidak | Currency untuk item; jika kosong, pakai `currency` kategori, lalu `default-currency` |
| `name` | Tidak | Nama tampilan item; jika kosong, nama material dipakai |
| `lore` | Tidak | Lore custom item, sebagai list string. Lore ini ditampilkan, lalu baris harga beli dan harga jual selalu ditambahkan di bawahnya. Jika kosong, lore generated dipakai. |

Aturan lain:

- `rows` kategori/halaman dibatasi 1–6; slot harus dalam batas `rows * 9`.
- Slot duplikat dalam halaman yang sama akan dilewati dengan warning di console.
- Harga per 1 item; beli 64 akan memakai 64 x harga, dan jual 64 akan memberi 64 x harga.
- `currency` di level kategori berlaku untuk semua item tanpa override. Item dapat mengoverride dengan `currency`.
- `lore` level kategori dipakai untuk ikon kategori, bukan item. Item dapat punya `lore` sendiri. Lore item custom tetap ditampilkan, lalu baris harga beli/jual selalu ditambahkan di bawahnya; hint quick action hanya muncul untuk lore generated.
- Kategori tanpa `currency` memakai `default-currency`.
- `pages` bersifat map; key `page1`, `page2`, dst. hanya ID halaman, bukan slot. Urutan halaman mengikut susunan key tersebut.
- `button.previous_button`, `button.back_button`, dan `button.next_button` masing-masing memakai `slot`, `display_name`, `lore`, dan `item`.
  - `previous_button` hanya dipasang di halaman 2 dan seterusnya (bukan halaman 1).
  - `next_button` hanya dipasang kecuali di halaman terakhir.
  - `back_button` hanya dipasang di halaman 1; kalau tidak dikonfigurasi, tombol back lama dari `back-button` di `config.yml` tetap dipakai di halaman 1. Di halaman berikutnya tidak ada tombol back.
  - Karena tombol tampil sesuai halaman, `previous_button` dan `back_button` boleh memakai slot yang sama; keduanya tidak muncul di halaman yang sama.
  - Slot tombol menimpa item di slot yang sama jika ada tumpang tindih.

### Setup currency

1. Vault harus terhubung ke provider ekonomi. `vault-currency-id` harus sama dengan currency yang di-register Vault (biasanya `money`).
2. `default-currency` dipakai untuk item/kategori yang tidak mendefinisikan currency.
3. Untuk `coins`, ExcellentEconomy harus terpasang dan API-nya terdaftar. Jika EE tidak ada atau currency tidak ada, transaksi gagal dengan pesan `currency-unavailable`.
4. Provider dipilih berdasarkan ID currency: `money` umumnya dari Vault, sedangkan currency EE lain seperti `coins` dari ExcellentEconomy. Urutan provider membuat `money` memakai Vault bila Vault mendukungnya.
5. Format uang disediakan provider, bukan hardcoded. Jadi simbol/format bisa berbeda antar currency.
6. Beli dan jual memakai currency yang sama untuk item tersebut. Beli money dan jual coins pada item yang sama belum didukung.
7. Jika EE 2.8.0 tidak berjalan di Paper 26.3, cShop tetap memakai Vault. Namun kalau `default-currency` atau item memakai `coins`, transaksi akan gagal karena provider EE tidak tersedia.

## Cara menggunakan GUI

1. Jalankan `/shop` atau `/cshop`.
2. Klik ikon kategori di menu utama.
3. Di menu kategori:
   - Klik kiri/kanan pada item: ditunda dulu, tidak membeli/menjual; nanti dialihkan ke GUI pembelian sesuai jumlah.
   - Klik tombol kembali: kembali ke menu utama.
   - Tombol previous hanya muncul di halaman 2+, back hanya di halaman 1, dan next tidak muncul di halaman terakhir. Klik tombol yang ada untuk pindah halaman/kembali.
4. Cooldown 250 ms mencegah click spam; drag di GUI kategori dibatalkan.
5. Pesan error menunjukkan uang kurang, inventory penuh, item tidak cukup, currency tidak tersedia, atau transaksi gagal.

### Perintah jual

- `/sellhand`: menjual seluruh stack item di main hand. Item non-jual memberi pesan error. Keberhasilan menampilkan Action Bar `+<nominal>`.
- `/sell hand`: sama dengan `/sellhand`, menjual seluruh stack main hand.
- `/sell handall`: menjual semua item jual di main hand + offhand. Kalau keduanya memakai item sama, jumlah digabung.
- `/sell all`: menjual main hand, semua inventory, dan offhand, tanpa armor. Proses batch: validasi semua dulu, baru hapus/deposit; kalau deposit gagal, sukses sebelumnya di-refund dan inventory dikembalikan. Tanpa konfirmasi.
- `/sell [item] [jumlah]`: menjual item tertentu. Jika jumlah tidak diisi, default 1. Contoh: `/sell diamond 16`.
  - `hand`, `handall`, dan `all` dianggap subcommand, bukan nama item.
  - `[item]` bisa material (`diamond`, `minecraft:diamond`) atau nama item di config. Argumen item satu token; nama dengan spasi gunakan material.
  - Jika jumlah lebih besar dari stok, command menolak dan menampilkan stok tersedia.
  - Jika item ada di beberapa kategori dengan harga berbeda, harga kategori pertama dipakai.
  - Keberhasilan menampilkan Action Bar `+<nominal>`.
- `/sell`: membuka chest jual 6 baris yang kosong, mirip chest biasa.
  - Tidak ada tombol dan tidak ada aturan klik khusus. Gunakan drag/klik chest normal untuk memindahkan item.
  - Untuk menjual sebagian suatu stack, pindahkan hanya bagian yang diinginkan ke chest (mis. satu item) sebelum menutup. Item yang tetap di inventory tidak terjual.
  - Menutup chest dengan ESC/X akan menjual semua item jual di dalamnya dan mengembalikan item non-jual ke inventory (slot kosong pertama). Kalau tidak ada slot kosong, item non-jual di-drop di lokasi player dan GUI tidak ditampilkan lagi.
  - Kalau drop gagal, GUI ditampilkan lagi sebagai fallback. Item yang ter-drop bisa diambil ulang/diambil orang lain.
  - Untuk membatalkan jual, keluarkan item dari chest sebelum menutup; item di luar chest tidak dijual.
- Keberhasilan jual selalu memakai Action Bar, bukan chat: `/sellhand`, `/sell hand`, `/sell handall`, `/sell all`, `/sell [item] [jumlah]`, dan chest `/sell` menampilkan `+<nominal>`. Pada transaksi dengan beberapa currency, total ditampilkan per currency, dipisahkan ` | `. Error tetap chat.
- `/sell [item]`, `/sell hand`, `/sell handall`, dan `/sell all` tidak membuka chest; mereka langsung menjual. Jika chest jual masih terbuka, command memberi pesan "GUI jual masih terbuka".

Belum ada panel jumlah/preview total di chest jual, dan sell all lewat GUI kategori masih 1/64. Jual cepat di GUI kategori sudah tidak aktif: klik kiri/kanan tidak membeli atau menjual; nanti aksi ini dialihkan ke GUI pembelian sesuai jumlah yang dipilih.

## Build dan development

Requirements build: JDK 25 dan Maven Wrapper 3.9.16. Jika default Java di shell masih 21, set `JAVA_HOME` ke JDK 25 sebelum build.

```bash
./mvnw clean package
```

Output: `target/cShop-<version>-des<ddHHMM>.jar`, misal `cShop-1.2.43-des260925.jar` (Desember 26, 09:25). `target/cShop.jar` tidak dipakai sebagai hasil final; build menghapusnya setelah rename. Gunakan `TZ=Asia/Jakarta` jika ingin suffix berdasarkan WIB:

```bash
TZ=Asia/Jakarta ./mvnw clean package
```

Kalau tidak memakai `TZ`, suffix memakai timezone default JVM/build machine.

```bash
./mvnw test
```

Menjalankan unit test. Saat ini ada 2 test untuk resolusi currency (`CurrencyServiceTest`), bukan uji transaksi Bukkit lengkap.

Build memakai dependency provided: Paper API `26.3.build.278-stable`, VaultAPI `1.7`, ExcellentEconomy `2.8.0`, dan NightCore `2.17.2`. NightCore dipakai untuk compile; runtime EE 2.8.0 memakai NightCore versi EE. Uji provider EE di server wajib karena kompatibilitas EE 2.8.0 dengan Paper 26.3 tidak resmi.

Struktur utama:

- `plugin.yml` — command, permission, `api-version`, dependensi plugin.
- `config.yml` — konfigurasi utama.
- `Shops/config.yml` — menu utama dan kategori.
- `Shops/category/*.yml` — isi kategori.
- `src/main/java/me/cshop` — kode plugin.
- `pom.xml` — build dan dependency.
- `SCHEDULE.md` — rencana tahapan dan batasan.

## Troubleshooting

- **Plugin tidak aktif / "Vault / plugin economy tidak ditemukan"**: Vault dan provider ekonomi belum terpasang atau tidak terdaftar. Pastikan Vault dan ekonomi aktif sebelum cShop.
- **Pesan `currency-unavailable`**: currency ID tidak ada, EE tidak terpasang/API tidak terdaftar, atau `vault-currency-id` tidak sesuai currency Vault. Cek console dan konfigurasi currency.
- **Perubahan `default-currency`/`vault-currency-id` tidak berbeda setelah reload**: `/shop reload` tidak membangun ulang provider currency. Restart server.
- **EE 2.8.0 error/ tidak jalan di Paper 26.3**: EE 2.8.0 hanya resmi sampai 26.1.2. Cek console, coba EE versi lain yang mendukung 26.3, turunkan Paper, atau pakai Vault-only satu currency.
- **Item tidak muncul / slot kosong**: cek `material`, `slot`, `rows`, dan duplikat slot. Warning ada di console.
- **Item non-jual di chest jual**: saat chest ditutup, item non-jual dikembalikan ke slot kosong pertama hotbar/inventory player (slot 0–35); armor dan offhand tidak dihitung. Kalau tidak ada slot kosong di hotbar/inventory, item di-drop di lokasi player dan GUI tidak ditampilkan lagi; item drop bisa diambil ulang/diambil orang lain. Kalau drop gagal, GUI ditampilkan lagi sebagai fallback.
- **`/sell` menolak "item tidak ditemukan"**: cek material/nama item, stok, dan apakah item punya harga `sell` di kategori. Untuk `/sell [item] [jumlah]`, stok dibaca dari inventory player, bukan ender chest.
- **`/sell all` menjual lebih banyak dari yang diinginkan**: memang luas dan tanpa konfirmasi, tapi tidak armor. Gunakan `/sell [item] [jumlah]` untuk selektif.
- **Harga duplikat masih beda di file config**: cShop menyamakan harga di memori saat load ke kategori pertama. File YAML tidak ditulis ulang; edit semua harga atau ubah urutan kategori bila ingin harga lain.
- **Konfigurasi tidak berubah**: pastikan Anda mengedit file di `plugins/cShop/`, bukan file di jar; jalankan `/shop reload` sebagai admin, atau restart. Perubahan provider currency butuh restart.
- **Build gagal**: pastikan JDK 25, `./mvnw` bisa dijalankan, dan koneksi internet tersedia untuk dependency.
- **Build error `release version 25 not supported`**: default Java di shell belum 25. Set `JAVA_HOME` ke JDK 25, lalu jalankan `./mvnw clean package` lagi.

## Limitations dan roadmap

- GUI jumlah/preview total dan sell all lewat GUI kategori masih Fase 1. Perintah sell dan chest jual normal sudah ada, tetapi belum ada panel jumlah.
- Chest jual memakai perilaku chest normal; item non-jual dikembalikan ke inventory slot kosong pertama, atau di-drop di lokasi player kalau tidak ada slot kosong. Item drop bisa diambil ulang/diambil orang lain.
- `/sell all` luas dan tanpa konfirmasi, tetapi tidak armor; hati-hati saat memakainya.
- Harga duplikat disamakan saat load ke harga kategori pertama. File config tidak ditulis ulang; bila admin mengedit harga lama, hasil setelah reload bisa berubah lagi.
- Validasi identitas item (nama/lore/enchantment) sebelum jual — agar item meta sama tidak ikut terjual.
- Per-item permission, halaman, price modifier, jenis item, API/event, dan versi config/migrasi — tahap berikutnya.
- Pemisahan currency beli/jual per item, bila dibutuhkan.

Lihat `SCHEDULE.md` untuk rincian fase, kriteria selesai, dan risiko.

## Pemeliharaan README

README ini adalah bagian dari proyek, bukan dokumentasi sekali jadi. Setiap perubahan pada command, permission, key config, perilaku transaksi, build, atau dependency wajib memperbarui bagian terkait di sini. Kalau fitur selesai, pindahkan dari Batasan/Limitations ke Fitur. Kalau key baru ditambahkan, tambahkan ke tabel dan contoh YAML. Kalau batasan berubah, perbarui Troubleshooting dan Limitations. Jangan biarkan README menyebut fitur yang belum ada.

Changelog singkat:

| Tanggal | Versi | Ringkasan |
|---|---|---|
| 2026-12-25 | 1.0.0 | README awal: Paper 26.3/Java 25, multi-currency Vault/EE, rollback transaksi, cooldown/drag, build wrapper, dan batasan. |
| 2026-12-25 | 1.0.0 | Fitur sell: `/sellhand`, `/sell [item] [jumlah]`, GUI jual drag/auto-sell-on-close, restore slot non-jual, normalisasi harga duplikat ke kategori pertama, dan non-jual tanpa penggabungan. |
| 2026-12-25 | 1.0.0 | Penyesuaian `/sell`: chest 6 baris normal tanpa tombol/aturan klik; non-jual dikembalikan ke inventory; notifikasi keberhasilan jual memakai Action Bar `+<nominal>`, termasuk agregasi per currency di chest. |
| 2026-12-26 | 1.1.0 | Fase 1.1: `/sell hand`, `/sell handall`, `/sell all` batch dengan validasi, rollback/refund deposit, Action Bar per currency, tab completion, dan fallback drop non-jual saat inventory penuh. |
| 2026-12-26 | 1.2.0 | Fase 1.2: lore custom per item dengan harga beli/jual tetap ditampilkan di bawah lore, halaman `pages`, tombol `previous_button`/`back_button`/`next_button` dengan slot/display_name/lore/item, dan `/sell all` tanpa armor. |
| 2026-12-26 | 1.2.40 | Perbaikan: non-jual di chest jual hanya menempatkan ke slot hotbar/inventory 0–35 (bukan armor/offhand); klik kiri/kanan pada item kategori ditunda; build menghasilkan `cShop-<version>-des<ddHHMM>.jar`; default kategori `food.yml` ditambahkan. |
| 2026-12-26 | 1.2.41 | Tombol navigasi bersifat per halaman: previous hanya halaman 2+, back hanya halaman 1, next tidak di halaman terakhir; `/sell` tab completion tidak lagi menampilkan `reload` dan menampilkan hand/handall/all/item. |
| 2026-12-26 | 1.2.42 | `food.yml` ikut disalin saat first run seperti `Example_block.yml`; `/sell` suggestion menaruh `hand`/`handall`/`all` di depan item dan menambah batas suggestion. |
| 2026-12-26 | 1.2.43 | `/sell` tab completion hanya menampilkan `hand`/`handall`/`all`; item jual dihapus dari suggestion. |