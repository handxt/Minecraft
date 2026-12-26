# SCHEDULE — Pengembangan cShop menuju ShopGUI+-like

**Lokasi:** `Plugin/cShop/SCHEDULE.md`
**Acuan:** dokumentasi ShopGUI+ di `docs.brcdev.net` dan kode cShop yang ada.
**Status:** Fase 0 build/abstraksi/transaksi dasar sudah diimplementasikan dan build hijau. Fase 1a — `/sellhand`, `/sell [item] [jumlah]`, dan chest jual normal (auto-sell on close, non-jual kembali ke inventory, notifikasi Action Bar) — sudah diimplementasikan. Fase 1.1 — command jual hand/handall/all — sudah diimplementasikan. Fase 1.2 — lore item dan halaman/tombol kategori — sudah diimplementasikan. Fase 1.3 — perbaikan non-jual slot, nonaktifkan klik cepat kategori, build bernama versi/tanggal/jam, dan default food — sudah diimplementasikan. Fase 1.4 — tombol navigasi per halaman dan `/sell` tab completion — sudah diimplementasikan. Fase 1.5 — first-run `food.yml` dan ordering suggestion `/sell` — sudah diimplementasikan. Fase 1.6 — menghapus item dari suggestion `/sell` — sudah diimplementasikan. Fase 1.7 — GUI pembelian berjumlah, tombol tambah/kurang, confirm, dan `Shops/gui.yml` global + override per kategori — sudah diimplementasikan; verifikasi runtime masih pending.

## Keputusan pending

- Item non-jual di chest jual: dikembalikan ke slot kosong inventory pertama. Keputusan ini disepakati.
- Jika tidak ada slot kosong: item non-jual di-drop di lokasi player, tidak perlu kembali ke GUI dan GUI tidak ditampilkan lagi. Status: PENDING verifikasi runtime; implementasi masuk Fase 1.1. Item yang ter-drop bisa diambil ulang/diambil orang lain.
- `/sell hand` = main hand; `/sell handall` = main hand + offhand; `/sell all` = main hand, seluruh inventory, dan offhand, tidak termasuk armor. Status: implementasi Fase 1.1; verifikasi runtime pending.

## 1. Tujuan

Mengembangkan cShop agar memiliki cakupan fungsi inti ShopGUI+, tetapi tetap ringan, mudah dikonfigurasi, dan aman. Target utama:

1. Transaksi beli/jual yang benar, mendukung jumlah fleksibel, dan tidak menyebabkan dupe atau kehilangan uang/item.
2. Item yang mewakili item Minecraft secara asli, bukan hanya material mentah: nama, lore, enchantment, ukuran stack, dan sejenisnya.
3. Banyak shop, banyak halaman, dan navigasi yang nyaman.
4. Harga dan ekonomi yang bisa disesuaikan.
5. Izin dan validasi yang melindungi server.
6. API/event untuk integrasi, setelah inti stabil.

cShop tidak perlu meniru 100% fitur ShopGUI+ di tahap awal. Prioritas adalah fitur yang paling sering dipakai dan paling berisiko jika salah.

## 2. Kondisi awal

- Proyek: Maven, Java 25, Paper API `26.3.build.+` (arah target), ExcellentEconomy API 2.8.0 sebagai dependency opsional/provided.
- Server Tuan: Paper 26.3, Java 25, ExcellentEconomy 2.8.0. cShop sekarang telah dipindah ke target Paper 26.3/Java 25 dan `api-version` 26.3; build bersih berhasil dengan JDK 25.
- Catatan kompatibilitas penting: dokumentasi ExcellentEconomy 2.8.0 menyebut support Paper 1.21.8 sampai 26.1.2, sehingga Paper 26.3 di luar rentang resmi tersebut. Kalau EE 2.8.0 benar-benar berjalan di 26.3, catat sebagai skenario yang perlu dipastikan; kalau tidak, cari versi EE yang mendukung 26.3 atau tunda integrasi EE. Jangan mengasumsikan support otomatis.
- Maven Wrapper (`./mvnw`) 3.9.16 dan JDK 25 dipakai untuk build. `./mvnw clean package` berhasil dengan 5 unit test; build tidak lagi mengandalkan `target/` yang lama.
- Fitur yang sudah ada: `/shop`, `/shop reload`, menu utama, kategori, item berbasis material/slot/buy/sell/nama, ekonomi Vault, klik kiri 1, shift-kiri 64, klik kanan jual 1, shift-kanan jual 64, `/sellhand`, `/sell [item] [jumlah]`, dan GUI jual drag/auto-sell-on-close.
- Fitur yang belum ada: sell all lewat GUI kategori, halaman, banyak shop, price modifier, jenis item (permission/enchantment/command/dummy/shop_link), per-item permission, API/event, dan setelan lanjutan ShopGUI+.
- Temuan teknis yang perlu diperbaiki sejak awal:
  - Return value `withdrawPlayer` dan `depositPlayer` belum dicek. Ini berisiko memberi item tanpa uang atau menghilangkan uang tanpa item bila gagal. (Sudah ditangani di Fase 0 ini dengan memeriksa `transactionSuccess()` dan rollback/restoration.)
  - Penjualan membandingkan item dengan item kosong material yang sama. Karena `isSimilar` di Paper 26.3 mengikuti `equals`, komponen seperti nama/lore/enchantment bisa membuat item tidak terdeteksi dan tidak terjual. Validasi identitas item eksplisit masih tersisa.
  - Tidak ada click cooldown, `maxStackSize`, `unstack`/`stacked`, atau penutupan GUI setelah transaksi. (Cooldown dan drag sudah ditambahkan; sisanya tersisa.)
  - Belum ada versi config, migrasi, atau test otomatis. (Test otomatis mulai ditambahkan; versi config/migrasi masih belum.)

### Multi-currency ExcellentEconomy

ExcellentEconomy mendukung banyak currency, tetapi Vault hanya mempublikasikan satu currency sebagai primary (`EconomyCurrency: money`). Currency lain seperti `coins` tetap bisa diakses lewat API ExcellentEconomy, bukan lewat Vault. Karena itu, kalau cShop hanya memakai `Economy` Vault, kita hanya bisa memakai satu currency pada satu waktu.

Untuk mendukung item berharga `money` dan item lain berharga `coins` sekaligus, cShop perlu abstraksi currency:

- `CurrencyService` yang mencari currency berdasarkan ID.
- Provider Vault untuk primary/fallback.
- Provider ExcellentEconomy API (`su.nightexpress.excellenteconomy.api.ExcellentEconomyAPI`) untuk semua currency EE, termasuk non-primary.
- Config `default-currency`, per-shop `economy`, dan per-item `economy`.
- Transaksi memakai currency yang sudah terresolve; bila currency tidak ada atau tidak aktif, transaksi gagal sebelum uang/item berubah.
- Beli dan jual memakai currency yang sama untuk item tersebut secara default. Bila Tuan butuh beli money dan jual coins pada item yang sama, itu perlu pemisahan `buy-currency`/`sell-currency` dan bisa ditambahkan kemudian.

Catatan penting: ShopGUI+ mendukung banyak ekonomi dan per-shop economy, plus custom economy lewat API; dari dokumen yang saya baca, nama ExcellentEconomy tidak disebut eksplisit. Jadi jangan mengasumsikan Vault saja cukup. Untuk EE, konektor API langsung adalah jalur yang paling jelas.

Kompatibilitas: server Tuan memakai Paper 26.3/Java 25 dan ExcellentEconomy 2.8.0. EE 2.8.0 mendukung Paper 1.21.8 sampai 26.1.2 menurut dokumentasinya, sehingga Paper 26.3 di luar rentang resmi. cShop juga harus pindah dari target 1.21.4/Java 21 ke 26.3/Java 25. Perlu verifikasi EE 2.8.0 benar-benar berjalan di 26.3; bila tidak, cari versi EE yang mendukung 26.3 atau tunda integrasi EE. Jangan mengasumsikan support otomatis.

## 3. Prinsip pengembangan

1. **Transaksi dulu, fitur lain kemudian.** Setiap fitur baru harus berdiri di atas beli/jual yang aman.
2. **Backward compatible.** Config cShop yang ada harus tetap bisa dibaca. Tambahkan key baru secara opsional; buat migrasi eksplisit bila struktur berubah.
3. **Atomik.** Uang dan item harus konsisten. Jika satu sisi gagal, ada rollback/refund/restoration. Jangan mengandalkan return value tanpa pemeriksaan.
4. **Fitur kecil, teruji, lalu digabung.** Setiap fase punya kriteria selesai dan bukti build/uji.
5. **Jangan menyalin semua fitur ShopGUI+.** Pilih yang relevan dengan server. Fitur canggih ditambahkan setelah inti stabil.
6. **Config eksplisit dan fail-safe.** Validasi material, slot, harga, dan ukuran GUI dengan warning jelas, bukan crash atau perilaku acak.
7. **Ukuran relatif, bukan janji waktu.** S = model/config/logika kecil; M = modul baru dengan uji lintas skenario; L = perubahan model/config luas plus kompatibilitas dan QA luas.

## 4. Urutan prioritas

| Prioritas | Fase | Alasan |
|---|---|---|
| P0 | Fase 0 — Fondasi, build, multi-currency, dan keamanan transaksi | Tanpa ini, fitur baru bisa menimbulkan dupe/kehilangan atau salah currency |
| P0 | Fase 1 — Alur beli/jual berjumlah dan sell lengkap | Ini perbedaan pengalaman terbesar dan paling sering dipakai |
| P0 | Fase 2 — Item kaya dan identitas item | Menentukan apakah jual/beli benar dan apakah harga sesuai |
| P1 | Fase 3 — Multi-shop, halaman, navigasi | Perlu model shop yang stabil, tetapi bukan inti transaksi |
| P1 | Fase 4 — Harga dinamis dan ekonomi | Nilai bisnis, tetapi butuh fondasi transaksi yang benar |
| P1 | Fase 5 — Izin, validasi, dan keamanan lanjutan | Harus ada sebelum item berdaya tinggi dan per-item permission |
| P2 | Fase 6 — Jenis item dan katalog luas | Ekspansi katalog, bergantung pada keamanan dan model item |
| P2 | Fase 7 — API, event, admin, dan localization | Ekosistem dan operasional, setelah fitur inti stabil |
| P2 | Fase 8 — Polish, performa, dan rilis | Penyempurnaan dan penerbitan |

Alasan urutan ini: transaksi adalah fondasi; identitas item menentukan keabsahan transaksi; multi-shop adalah skala; harga/ekonomi adalah nilai; izin/keamanan melindungi sebelum fitur berdaya tinggi; API dan polish adalah tahap akhir.

## 5. Peta fitur ShopGUI+ ke fase

| Dokumen ShopGUI+ | Fase cShop | Catatan |
|---|---|---|
| Commands & permissions | Fase 5 dan 7 | Per-item permission, admin command, command item nanti |
| Shops & items setup | Fase 2, 3, dan 6 | Meta item, halaman, jenis item, custom provider |
| Price modifiers | Fase 4 | Mulai permission-based, command-based kemudian |
| Changing currency names | Fase 4 | Prefix/suffix per economy |
| Controlling the item stack size | Fase 2 | `maxStackSize`, `unstack`, `stacked` |
| Hidden configuration options | Fase 5 dan 8 | Cooldown, permission cache, `closeGuiOnClick` |
| Config updates | Fase 0, 7, dan 8 | Versi config, migrasi, changelog |
| FAQ | tersebar | Banyak fitur/workaround dipakai di fase tertentu |
| API | Fase 7 | Event, provider, dan contoh implementasi |

## 6. Tahapan

### Fase 0 — Fondasi, build, multi-currency, dan keamanan transaksi

**Tujuan:** membuat dasar yang bisa diandalkan sebelum fitur GUI baru.

**Yang dikembangkan:**
- Samakan `api-version` dan target Paper/Java dengan versi server yang akan didukung.
- Catat versi server, Java, dan ExcellentEconomy. Target sekarang Paper 26.3/Java 25 dan sudah dipindah dari 1.21.4/Java 21; lanjutkan verifikasi runtime, termasuk apakah EE 2.8.0 benar-benar berjalan di 26.3.
- Selesaikan toolchain build: pasang Maven atau tambahkan Maven Wrapper, lalu verifikasi build bersih. Jangan mengandalkan `target/` yang sudah ada.
- Bangun abstraksi currency dan provider interface: Vault untuk primary/fallback, ExcellentEconomy API opsional untuk currency non-primary. Sudah ada `CurrencyService`, provider Vault, provider EE, dan config per-item/per-kategori. Transaksi aman untuk 1/64 sudah masuk; GUI sell/amount masuk Fase 1.
- Tambah config `default-currency` dan validasi nama currency. Bila provider atau currency tidak tersedia, gagal dengan pesan jelas, bukan mengasumsikan currency lain.
- Refactor transaksi: pisahkan logika beli/jual dari GUI. Gunakan hasil transaksi eksplisit, misalnya sukses/gagal plus alasan.
- Cek return value `withdrawPlayer`/`depositPlayer`. Jika gagal, lakukan rollback/refund/restoration. Untuk beli: validasi lalu kutip uang, beri item, dan kembalikan uang bila penambahan item gagal. Untuk jual: validasi lalu ambil item, deposit, dan kembalikan item bila deposit gagal.
- Tambah click cooldown sederhana, misalnya 250 ms, dan pastikan drag tetap dibatalkan.
- Tambah validasi config: material valid, slot dalam batas, baris 1-6, harga tidak negatif, dan peringatan untuk slot duplikat.
- Tambah kunci versi config dan hook migrasi, meski migrasi masih kosong.
- Tambah unit test untuk logika murni: format uang, kuota, free space, dan pembulatan. Tambahkan checklist manual untuk skenario transaksi.

**Status Fase 0 sekarang:**
- Build: `pom.xml` memakai Java 25 dan Paper API `26.3.build.278-stable`; `plugin.yml` memakai `api-version: 26.3` dan `softdepend: ExcellentEconomy`. `mvn clean package` berhasil dengan 5 unit test.
- Build memakai NightCore `2.17.2` sebagai dependency provided karena POM EE 2.8.0 tidak memindahkannya. Runtime EE 2.8.0 memakai NightCore versi EE; uji provider EE di server wajib karena EE 2.8.0 hanya resmi sampai Paper 26.1.2.
- Currency: `CurrencyProvider`, `VaultCurrencyProvider` (memeriksa `transactionSuccess()`), `ExcellentEconomyCurrencyProvider`, dan `CurrencyService`. Config `default-currency` dan `vault-currency-id`; setiap kategori/item bisa override dengan `currency`.
- Transaksi: beli/jual memeriksa provider, mengambil snapshot inventory, dan restore/refund bila gagal. Beli menanggapi penambahan item sebagian; jual mengembalikan item bila deposit gagal.
- Klik: cooldown 250 ms via `click-cooldown-ms`; drag tetap dibatalkan.
- Config: warning untuk slot duplikat dan harga negatif (< -1).
- Dokumentasi: `README.md` dan katalog root README diperbarui; README menjelaskan command, permission, config, build, batasan, dan aturan pemeliharaan.

**Masih belum:** GUI jumlah/preview total, sell all lewat GUI kategori, uji manual server dengan EE 2.8.0 di Paper 26.3, versi config/migrasi, dan validasi identitas item (nama/lore/enchantment). Perintah sell dan GUI jual sudah ada di Fase 1a.

**Kriteria selesai:** build bersih bisa diulang; `/shop` tetap berfungsi; simulasi gagal withdraw/deposit tidak menimbulkan dupe/kehilangan; cooldown bekerja; `api-version` konsisten; ada cara build yang dapat diulang.

**Ukuran:** S/M.

---

### Fase 1a — Perintah sell dan GUI jual (diimplementasikan)

**Tujuan:** memberi jual tanpa klik kanan, termasuk untuk pemain Bedrock, dan menambah `/sellhand` serta `/sell [item] [jumlah]`.

**Yang sudah dikembangkan:**
- `/sellhand` menjual seluruh stack main hand. Hanya main hand; offhand tidak dipakai.
- `/sell [item] [jumlah]`: jumlah default 1; item dicari dari material atau nama item; jika stok kurang, command menolak dan menampilkan stok tersedia.
- `/sell` tanpa argumen membuka chest jual 6 baris kosong, dengan perilaku chest normal. Tidak ada tombol Jual & Tutup/Kembalikan Semua/Batal dan tidak ada aturan klik khusus.
- Item dipindahkan lewat drag/klik chest normal. Untuk menjual sebagian, pindahkan hanya bagian yang diinginkan ke chest; item yang tetap di inventory tidak terjual.
- Menutup chest otomatis menjual semua item jual di dalamnya dan mengembalikan item non-jual ke inventory (slot kosong pertama). Kalau inventory tidak punya cukup slot kosong, proses ditolak dan chest ditampilkan lagi.
- `/sell [item]` dan `/sellhand` langsung menjual tanpa chest; jika chest jual masih terbuka, command menolak.
- Harga duplikat material disamakan ke harga kategori pertama saat load, termasuk harga beli dan jual. Penerapan di memori; file YAML tidak ditulis ulang.
- Notifikasi keberhasilan jual memakai Action Bar `+<nominal>` untuk `/sellhand`, `/sell [item] [jumlah]`, dan chest `/sell`. Pada chest dengan beberapa currency, total ditampilkan per currency. Error tetap chat.
- Pesan dan tab completion untuk perintah sell.

**Batasan Fase 1a:**
- Tanpa panel jumlah/preview total di chest jual.
- Item non-jual dikembalikan ke inventory, bukan slot asli, karena tidak ada tracking asal. Kalau inventory penuh, proses ditolak.
- `/sell [item]` membaca inventory player, tidak ender chest.
- Identitas item masih material/plain; item meta berbeda tidak terdeteksi.
- Belum ada uji server Paper 26.3/EE 2.8.0.

**Kriteria selesai Fase 1a:** build bersih; `/sellhand` menjual seluruh stack; `/sell item` default 1; `/sell item jumlah` menolak jika kurang stok; `/sell` membuka chest normal, item bisa drag/klik, tutup menjual/jumlahkan action bar, non-jual kembali ke inventory; partial sale ditolak jika non-jual tidak muat; harga duplikat sama; tidak ada dupe/kehilangan pada transaksi normal. Uji server dan kasus gagal deposit/withdraw masih perlu.

---

### Fase 1.1 — Command jual hand/handall/all (diimplementasikan)

**Tujuan:** memberi jual batch tanpa membuka GUI, dengan scope jelas dan transaksi yang lebih aman dari jual sebagian berurutan.

**Yang sudah dikembangkan:**
- `/sell hand`: menjual seluruh stack main hand. Sama seperti `/sellhand`.
- `/sell handall`: menjual semua item jual di main hand + offhand. Kalau main dan offhand memakai item sama, jumlah digabung jadi satu transaksi.
- `/sell all`: menjual semua item jual di main hand, seluruh inventory, dan offhand, tidak termasuk armor. Semua material jual digabung per item, lalu diproses batch.
- Batch menvalidasi semua lot dulu: bisa dijual, currency tersedia, dan stok cukup. Baru setelah itu item dihapus dan deposit dijalankan.
- Kalau deposit gagal setelah satu atau beberapa deposit berhasil, berhasil lalu di-refund mundur; inventory dikembalikan dari snapshot. Kalau refund gagal, pesan khusus dan ada log severe.
- Keberhasilan memakai Action Bar total per currency, dipisah ` | ` untuk banyak currency.
- Tab completion `/sell` menampilkan `hand`, `handall`, `all`, plus item jual.
- Item non-jual di chest `/sell`: kembali ke slot kosong pertama. Kalau tidak ada slot kosong, di-drop di lokasi player; GUI tidak ditampilkan lagi. Kalau drop gagal, GUI ditampilkan lagi sebagai fallback.

**Batasan Fase 1.1:**
- `/sell all` luas dan tanpa konfirmasi; semua inventory/offhand/main hand, tapi tidak armor. Ini bisa tidak disengaja jika kurang hati-hati.
- Item yang ter-drop berada di dunia dan bisa diambil ulang/diambil orang lain; tidak disimpan ke GUI.
- Tetap tanpa panel jumlah/preview GUI, dan quick action GUI kategori tetap 1/64.
- Identitas item masih material/plain; kebijakan currency/multi-currency belum berubah.
- Verifikasi runtime Paper 26.3/EE 2.8.0 masih pending.

**Kriteria selesai Fase 1.1:** `/sell hand`, `/sell handall`, dan `/sell all` bekerja untuk 1/64/stack ganda; stok kurang ditolak sebelum menghapus item; deposit gagal di tengah batch memulihkan inventory dan refund; non-jual tanpa slot kosong ter-drop tanpa membuka GUI; Action Bar benar; tidak ada dupe/kehilangan pada transaksi normal. Uji runtime masih perlu.

---

### Fase 1.2 — Lore item dan navigasi halaman kategori (diimplementasikan)

**Tujuan:** mengizinkan admin menyesuaikan lore per item dan tombol navigasi halaman di file `Shops/category/*.yml`, tanpa mengubah format harga/slot.

**Struktur yang didukung:**
- Setiap item bisa punya `lore` (list string, atau satu string). Lore custom ditampilkan, lalu baris harga beli dan harga jual selalu ditambahkan di bawahnya. Jika `lore` kosong, lore generated dipakai.
- `pages` adalah map halaman, misalnya `page1`, `page2`. Setiap halaman punya `title`, `rows`, dan `items`. Kalau `pages` tidak ada, `items` root menjadi satu halaman. Kalau `pages` ada, `items` root diabaikan.
- `button.previous_button`, `button.back_button`, dan `button.next_button` masing-masing memakai `slot`, `display_name`, `lore`, dan `item`.
- `previous_button`/`next_button` hanya dipasang jika kategori punya lebih dari satu halaman. `back_button` kembali ke menu utama; kalau tidak dikonfigurasi, tombol back lama dari `back-button` di `config.yml` dipakai.
- Slot tombol menimpa item di slot yang sama bila tumpang tindih.

**Batasan:**
- Halaman masih sangat sederhana: tanpa animasi, halaman tambahan, atau validasi konsistensi halaman selain slot/harga.
- `lore` item hanya untuk tampilan; masih dipakai identitas material/plain untuk jual, jadi lore tidak membuat item berbeda untuk transaksi.
- Tombol previous/next tidak muncul untuk kategori satu halaman.
- Perlu uji runtime dengan YAML `pages`/`button` dan skenario navigasi.

**Kriteria selesai Fase 1.2:** item dengan `lore` menampilkan lore custom lalu harga beli/jual di bawahnya; halaman berpindah benar dengan previous/next; back ke menu utama; tombol tidak muncul/berfungsi pada kategori satu halaman sesuai konfigurasi; harga/slot tetap valid; build dan test hijau. Uji runtime masih perlu.

---

### Fase 1.3 — Perbaikan sell GUI, klik cepat, build naming, dan default food (diimplementasikan)

**Tujuan:** memperbaiki bug pengembalian item non-jual, menonaktifkan quick action kategori, membuat artefact build mudah dikenali, dan menambahkan default `food.yml`.

**Isi:**
- Item non-jual di chest `/sell` hanya ditempel ke slot 0–35 (hotbar + inventory utama). Armor 36–39 dan offhand 40 tidak dihitung sebagai slot kosong. Kalau tidak ada slot kosong di 0–35, item di-drop.
- Klik kiri/kanan/shift pada item di menu kategori tidak membeli/menjual. Nanti aksi ini dialihkan ke GUI pembelian sesuai jumlah. Tombol halaman/back tetap berfungsi.
- Build menghasilkan `target/cShop-<version>-des<ddHHMM>.jar`, contoh `cShop-1.2.40-des260824.jar`; `target/cShop.jar` dihapus setelah rename. `TZ=Asia/Jakarta` dipakai agar suffix WIB.
- Versi diubah ke `1.2.40`. Default `Shops/category/food.yml` dan entri `food` di `Shops/config.yml` ditambahkan.
- Konfigurasi default `lore.hint-buy`/`lore.hint-sell` dikosongkan karena quick action kini nonaktif.

**Batasan:**
- `/sell` chest normal masih memakai klik untuk menjual; yang ditunda adalah quick action di GUI kategori. Nanti chest jual perlu diselaraskan bila klik dibawa ke GUI pembelian.
- Suffix build memakai timezone JVM/build machine; gunakan `TZ=Asia/Jakarta` untuk WIB.
- Default `food.yml` memakai `sweet_berries` (item sweet berries) dan `netherite_leggings`; pastikan server punya material ini.
- Tombol previous/back di config default sebelumnya sama-sama slot 18; default yang disediakan memakai back slot 19 agar keduanya tampil.

**Kriteria selesai Fase 1.3:** non-jual tidak masuk armor/offhand; klik item kategori tidak membeli/menjual; build menghasilkan jar bernama versi/des/tanggal/jam/menit dan `cShop.jar` tidak ada; default food dimuat tanpa warning slot duplikat; build/test hijau. Uji runtime masih perlu.

---

### Fase 1.4 — Tombol navigasi per halaman dan tab completion `/sell` (diimplementasikan)

**Tujuan:** menghindari tombol yang tidak berfungsi di halaman ujung dan membuat `/sell` punya suggestion yang benar.

**Isi:**
- `previous_button` hanya dipasang di halaman index > 0.
- `back_button` hanya dipasang di halaman index 0. Kalau tidak dikonfigurasi, back default dari `back-button` juga hanya di halaman 1.
- `next_button` hanya dipasang jika bukan halaman terakhir.
- Karena tombol syarat, `previous_button` dan `back_button` boleh memakai slot sama; keduanya tidak tampil di halaman yang sama.
- `categoryButtonAction` juga memvalidasi kondisi halaman, jadi slot tombol yang tidak tampil tidak menjalankan aksi.
- Tab completion: `reload` hanya untuk `/shop` atau `/cshop` dan admin. `/sell` sekarang menampilkan `hand`, `handall`, `all`, dan item jual; `/sell` tidak menampilkan `reload`.
- Versi diubah ke `1.2.41`.

**Batasan:**
- Jika kategori hanya satu halaman, previous/next tidak ada dan back tetap ada.
- Jika tombol dikonfigurasi di luar halaman/slot, tombol tetap tidak muncul sesuai kondisi halaman.
- `/sell` suggestion item memakai nama material, bukan nama tampilan; untuk nama bertanda spasi, gunakan material atau tab completion material.

**Kriteria selesai Fase 1.4:** halaman 1 hanya back + next (bila next ada); halaman 2 hanya previous (bila terakhir); halaman terakhir hanya previous (bila ada); `/sell` + Tab menampilkan subperintah/item dan bukan reload; build/test hijau. Uji runtime masih perlu.

---

### Fase 1.5 — First-run food.yml dan ordering suggestion /sell (diimplementasikan)

**Tujuan:** `food.yml` tersedia otomatis saat first run seperti `Example_block.yml`, dan `/sell` suggestion menempatkan subperintah di depan item.

**Isi:**
- `CShop.onEnable` kini memanggil `saveIfMissing("Shops/category/food.yml")`.
- `Shops/config.yml` default sudah memuat entri `food` di slot GUI 28.
- Tab completion `/sell` menambahkan `hand`, `handall`, `all` lebih dulu, lalu item jual; batas suggestion dinaikkan dari 20 ke 50.
- `reload` tetap hanya untuk `/shop`/`/cshop` admin.

**Batasan:**
- First run berarti `plugins/cShop/Shops/config.yml` dan folder belum ada. Kalau `Shops/config.yml` sudah ada tanpa entri `food`, plugin tidak menambahkan entri otomatis; perlu tambahkan `food` manual atau hapus config untuk test first run.
- Suggestion `/sell` memakai nama material, bukan nama tampilan. Untuk nama bertanda spasi, gunakan material.
- Batas 50 suggestion; kalau lebih dari 50 item jual, sebagian item mungkin terpotong meski subperintah tetap di depan.

**Kriteria selesai Fase 1.5:** install fresh menghasilkan `Shops/category/food.yml` dan entri `food`; `/sell` + Tab menampilkan subperintah lalu item; `/sell` tidak menampilkan `reload`; build/test hijau. Uji runtime masih perlu.

---

### Fase 1.6 — Hilangkan item dari suggestion `/sell` (diimplementasikan)

**Tujuan:** `/sell` + Tab hanya menampilkan subperintah, bukan nama item.

**Isi:**
- `onTabComplete` untuk `/sell` dengan satu argumen hanya mengembalikan `hand`, `handall`, `all` yang cocok dengan prefix.
- Suggestion item jual dihapus; `sellableSuggestions` tidak lagi dipakai di jalur tab completion.
- `/sell` dengan dua argumen masih menampilkan `1`, `16`, `64` jika first arg bukan subperintah.
- `reload` tetap hanya untuk `/shop`/`/cshop` admin.

**Batasan:**
- Item jual tidak muncul di tab completion; pemain harus mengetik material/nama sendiri.
- Jika first arg bukan subperintah dan kedua argumen di-Tab, nomor jumlah tetap muncul.

**Kriteria selesai Fase 1.6:** `/sell` + Tab hanya menampilkan subperintah; `/sell hand` + Tab di argumen kedua tidak menampilkan subperintah; build/test hijau. Uji runtime masih perlu.

---

### Fase 1.7 — GUI pembelian berjumlah dan config tampilan (diimplementasikan)

**Tujuan:** klik kiri/kanan pada item kategori membuka GUI beli berjumlah, dengan tombol tambah/kurang, preview item, dan konfirmasi. Tampilan GUI dapat dikustomisasi lewat `Shops/gui.yml` global + override per kategori.

**Isi:**
- Klik kiri/kanan pada item kategori yang bisa dibeli membuka GUI 4 baris. Item yang tidak bisa dibeli memberi pesan error.
- Slot 10/11/12: `+32`/`+16`/`+1` dengan `lime_stained_glass_pane`. Slot 14/15/16: `-1`/`-16`/`-32` dengan `red_stained_glass_pane`.
- Slot 13: item yang dibeli dengan `amount = quantity`; lore asli dipertahankan lalu ditambah `Jumlah`, `Harga/unit`, dan `Total` memakai format currency.
- Slot 31: back ke halaman kategori (default `COMPASS`). Slot 32: chest placeholder (default `CHEST`, tanpa aksi). Slot 33: confirm emerald; lore total berwarna hijau jika cukup uang, merah jika kurang; klik membeli.
- Quantity awal 1; maksimum `min(64, max stack item)`. Tombol `+32`/`-32` hanya tampil jika maksimum ≥ 32; `+16`/`-16` hanya jika ≥ 16; `+1`/`-1` selalu tampil. Tambah/kurang clamp ke batas; kurang dari 1 tetap 1.
- Setelah beli sukses, GUI tetap terbuka dengan quantity sama. Confirm diperbarui sesuai saldo. Kalau inventory penuh, item drop di lokasi player; kalau drop gagal, inventory dikembalikan dan uang dikembalikan.
- `Shops/gui.yml` memuat `global` dan `categories.<id>`; override per kategori digabung dengan global. Hanya material/nama/lore/posisi slot yang dikustomisasi; aksi tombol tetap.
- `/shop reload` memuat ulang `gui.yml` bersama kategori. Build versi 1.2.44; jar memakai nama versi/des<ddHHMM>.

**Batasan:**
- Chest di slot 32 masih placeholder; fitur chest nanti.
- GUI beli belum bisa menjual; jual tetap command/chest `/sell`.
- Belum ada uji runtime Paper 26.3/EE 2.8.0 untuk GUI ini.

**Kriteria selesai Fase 1.7:** build/test hijau; `gui.yml` ikut jar; tombol sesuai aturan quantity; confirm berubah warna; inventory-full drop dan drop-fail refund; runtime GUI perlu diuji. Build/test saat ini hijau, verifikasi runtime pending.

---

### Fase 1 — Alur beli/jual berjumlah dan sell lengkap

**Tujuan:** mengubah transaksi dari hanya 1/64 menjadi jumlah sesuai keinginan, tanpa menghilangkan kecepatan quick action.

**Yang dikembangkan:**
- GUI jumlah saat item diklik untuk beli dan jual: tampilkan jumlah, harga total, dan kuota maksimum.
- Untuk jual: kuota maksimum berdasarkan item yang dimiliki, harga sell, dan currency yang sama. Sediakan aksi sell all dan tombol konfirmasi/batal.
- Batasi oleh balance, free space, ukuran stack maksimum, dan nanti `maxStackSize` per item. Tampilkan alasan gagal, bukan pesan generik.
- Pertahankan quick action: kiri 1, shift-kiri 64, kanan jual 1, shift-kanan 64.
- Opsi menutup GUI setelah konfirmasi; opsi `quickBuySell` untuk tetap di GUI.
- Pesan/placeholder global: berhasil, gagal, jumlah, total, kuota maksimum, dan currency. Pesan per shop/item datang di fase berikutnya.
- Transaksi jual harus atomik: validasi meta/kuota, hapus item, deposit; bila deposit gagal, kembalikan item. Transaksi beli punya rollback/refund yang setara.
- Setelah GUI stabil, tambahkan perintah sell dasar `/sell hand`, `/sell handall`, dan `/sell all [shop]`.
- Pastikan GUI tidak bisa diinteraksi selama transaksi, dan drag tetap dibatalkan.

**Kriteria selesai:** menguji beli/jual 1/10/64/maksimum, uang kurang, inventory penuh, tepat kuota, batal, shift-click, penutupan GUI, tidak ada dupe/kehilangan, jual tanpa item, penolakan meta berbeda, rollback deposit gagal, sell all, dan kombinasi currency `money` plus `coins`.

**Ukuran:** M/L.

---

### Fase 2 — Item kaya dan identitas item

**Tujuan:** membuat item toko mewakili item Minecraft secara asli, bukan hanya nama material.

**Yang dikembangkan:**
- Kembangkan model item: material + data/damage, quantity, nama, lore, enchantment, custom model data. Tambahkan potion, firework, spawn egg, dan mob spawner sesuai kebutuhan.
- Tambah `maxStackSize` per item, `unstack`/`stacked`, dan opsi `enforceDefaultStackSize` jika diperlukan.
- Tampilkan meta di GUI dan simpan meta saat membeli. Pastikan item yang masuk inventory benar-benar sama dengan item toko.
- Terapkan `compareMeta`/`stripItemMeta`: penjualan hanya diterima jika meta cocok saat diaktifkan; pembelian memberi meta toko. Pilih default yang aman dan dokumentasikan serta migrasikan config.
- Pastikan kuota dan harga memakai item yang benar, bukan hanya nama material.

**Kriteria selesai:** beli/jual item enchanted, renamed, potion, dan item bertumpuk dengan benar; penjualan meta berbeda ditolak sesuai kebijakan; ukuran stack benar; config sederhana lama tetap jalan.

**Ukuran:** M/L.

---

### Fase 3 — Multi-shop, halaman, dan navigasi

**Tujuan:** dari satu menu utama plus kategori menjadi jaringan shop yang siap diperluas.

**Yang dikembangkan:**
- Model `Shop` dan `ShopItem` dengan `page` dan `slot`. Dukung banyak shop, satu file per shop atau satu file utama.
- Main menu `shopMenuItems`: ikon, nama, lore, dan slot untuk banyak shop.
- Halaman: entri `page`, `namePerPage`, tombol previous/next/back yang dikonfigurasi termasuk item/slot dan multi-slot, serta ukuran GUI 9-54.
- Shop link antar shop. Tambahkan dummy button/commandsOnClick dasar.
- Migration: baca `Shops/config.yml` dan `category/*.yml` sebagai kompatibilitas, plus importer atau mapping eksplisit.

**Kriteria selesai:** dua shop atau lebih, halaman berulang, navigasi dan link berfungsi, config lama tetap terbaca, slot tidak bentrok, dan pagination benar.

**Ukuran:** M/L.

---

### Fase 4 — Harga dinamis dan ekonomi

**Tujuan:** harga dan mata uang bisa disesuaikan, bukan tetap fixed.

**Yang dikembangkan:**
- Price modifier berbasis permission lebih dulu: `pricemodifiers.yml`, scope GLOBAL/SHOP/ITEM, tipe BOTH/BUY/SELL, nilai multiplier, dan permission node. Evaluasi global, lalu shop, lalu item; modifier terbaik dipilih; default 1.0 diabaikan bila ada modifier lain.
- Price modifier berbasis perintah setelah itu, beserta perintah add/reset/check modifier.
- Per-shop economy (Vault/EXP/custom melalui API nanti) dan prefix/suffix currency per economy.
- Pesan per shop/item dan override click action (kiri/kanan, mungkin tengah).
- Uji desimal dan pembulatan secara hati-hati; hindari harga negatif atau overflow.

**Kriteria selesai:** diskon/tambahan harga per rank/world/shop, ekonomi per shop, format currency, pesan, dan reset modifier berfungsi; tidak ada harga aneh atau selisih pembulatan.

**Ukuran:** M/L.

---

### Fase 5 — Izin, validasi, dan keamanan lanjutan

**Tujuan:** melindungi ekonomi dan server sebelum fitur berdaya tinggi ditambahkan.

**Yang dikembangkan:**
- Per-item permission (`shopguiplus.item.<shop>.<id>`, termasuk wildcard), `requiredPermissions`, worlds whitelist/blacklist, dan `denyDirectAccess`.
- Izin beli/jual per item dan izin perintah sell; pastikan jual memakai currency yang sudah terresolve dan tidak menyentuh currency lain.
- Default `compareMeta`/`stripItemMeta` global/per-item; pastikan penjualan meta berbeda ditolak.
- Anti-dupe: cooldown, transaksi terkunci/rollback, penanganan close/quit di tengah transaksi, drag, inventory penuh, dan edge case stack.
- Permission cache opsional setelah keamanan dasar benar, dengan peringatan performa.
- Admin command: reload, check modifier, daftar shop/item, dan debug.

**Kriteria selesai:** uji izin/world/direct access, transaksi gagal dan rollback, spam klik, close/quit di tengah transaksi, dan tidak ada dupe/kehilangan.

**Ukuran:** M/L.

---

### Fase 6 — Jenis item dan katalog luas

**Tujuan:** memperluas apa yang bisa dibeli/dijual.

**Yang dikembangkan:**
- Jenis item: permission (single/multiple/world), enchantment, command (`commands`, `commandsLimit`, `runSingleCommand`, `requireInventorySpace`, `runAsBuyer`), dummy, dan shop_link.
- Custom item provider: antarmuka dulu, lalu plugin populer seperti Oraxen, Nexo, ItemsAdder, MMOItems, MythicMobs, dan Slimefun sesuai kebutuhan.
- Dokumentasi meta/material/enchantment dan contoh config.
- Command item: default aman, diuji di server test, dan tidak dipakai di produksi tanpa review.

**Kriteria selesai:** setiap jenis item berfungsi, command item diuji, contoh provider build, dan tidak ada eksekusi perintah yang tak terduga.

**Ukuran:** L.

---

### Fase 7 — API, event, admin, dan localization

**Tujuan:** membuka ekosistem dan mempermudah operasional server.

**Yang dikembangkan:**
- API/event: pre/post transaction, open shop, dan event lain yang relevan. Beri versi API dan contoh plugin.
- `EconomyProvider`/`ItemProvider` untuk ekonomi/item custom.
- Perintah sell lengkap (`/sell hand`, `/sell handall`, `/sell all [shop]`) dan varian admin untuk player lain, beserta permission dan dokumentasi.
- Admin command, permission, multilang `lang.yml`, migrasi/versi config, dan dokumentasi.

**Kriteria selesai:** plugin pihak ketiga bisa memakai API, contoh build, migrasi config berjalan, pesan bisa lokal, dan dokumentasi diperbarui.

**Ukuran:** M/L.

---

### Fase 8 — Polish, performa, dan rilis

**Tujuan:** mengasah fitur dan melepas versi yang dapat dipercaya.

**Yang dikembangkan:**
- Custom GUI jumlah, multi-slot tombol, `closeGuiOnClick`, `quickBuySell`, buy full inventory, format angka, pesan receipt, dan batas stack enchantment.
- Performa: permission cache, lazy loading, shop/halaman besar. Jangan memindahkan inventory/ekonomi ke thread lain tanpa alasan kuat.
- QA matrix: Paper 1.21.4/Java 21, dunia/gamemode, edge case inventory, klik bersamaan, restart, disable/enable, dan config lama.
- Packaging: versi, changelog, migrasi config, build rilis, dan dokumentasi.

**Kriteria selesai:** release candidate plus QA, tanpa masalah kritis, dokumentasi config lengkap, dan ada rencana rollback.

**Ukuran:** M.

## 7. Langkah pertama yang disarankan

Mulai dari Fase 0 dan Fase 1, bukan langsung menambahkan banyak fitur:

1. Rapikan build dan `api-version`, catat versi server/Java/EE, lalu samakan target dan verifikasi build bisa diulang.
2. Bangun abstraksi currency dan provider (Vault plus ExcellentEconomy API opsional), tambah `default-currency`, dan uji resolusi `money` serta `coins`.
3. Perbaiki transaksi beli/jual: cek return uang, tambah rollback/refund, dan uji skenario kegagalan.
4. Tambah click cooldown dan validasi config dasar.
5. Bangun GUI jumlah untuk beli dan jual, tambahkan sell all, lalu perintah sell dasar.
6. Setelah itu, lanjut ke item kaya dan identitas meta.

Jika Tuan ingin versi paling minimal dulu: Fase 0 + Fase 1 + perbaikan identitas item dasar (nama/lore/enchantment) sudah memberi perbedaan besar tanpa langsung membangun seluruh ShopGUI+.

## 8. Risiko dan mitigasi

| Risiko | Dampak | Mitigasi |
|---|---|---|
| Migrasi config merusak server lama | Toko tidak dimuat atau item hilang | Dukung schema lama, versi config, backup, dan migrasi eksplisit |
| Vault tidak menjamin transaksi atomik | Dupe atau kehilangan uang/item | Cek return, rollback/refund, uji injeksi kegagalan |
| ExcellentEconomy hanya satu currency di Vault | Currency non-primary tidak terpakai lewat Vault | Pakai API EE untuk non-primary; pilih satu provider per currency |
| Versi server/EE tidak cocok dengan target cShop | Build atau runtime gagal | Samakan versi sebelum coding; catat versi target dan EE |
| Dua provider dipakai bersamaan | Debit/kredit ganda | Resolve currency ke satu provider; jangan campur Vault dan EE untuk currency yang sama |
| Edge case stack/meta | Item salah jual atau tidak bisa jual | Uji potion, firework, enchanted, renamed, dan max stack |
| Command item disalahgunakan | Perintah tak terduga | Default aman, review admin, uji di server test, batasi placeholder |
| Cakupan terlalu luas | Proyek melebar dan tenggat bergeser | Freeze fitur per fase, fokus kriteria selesai, tunda API dan polish |
| Kompatibilitas Paper/Java | Build atau runtime gagal | Samakan target dengan versi server/EE, verifikasi build bersih, dan tandai versi |

## 9. Yang sengaja ditunda

- API penuh dan provider untuk setiap plugin custom, sebelum inti stabil.
- Command-based price modifier, setelah permission-based sudah matang.
- Pisahan currency beli dan jual pada item yang sama, jika belum perlu.
- Localisasi penuh dan hidden option kompleks, setelah config dasar stabil.
- Seluruh fitur ShopGUI+ yang tidak relevan dengan kebutuhan server Tuan.

## 10. Kriteria global "selesai"

- Build bisa diulang dari clean.
- Config lama tetap terbaca; config baru memakai key opsional dan migrasi yang jelas.
- Tidak ada dupe/kehilangan uang/item dalam skenario kegagalan transaksi.
- Uji manual dan/atau otomatis untuk setiap fase sudah dijalankan.
- Dokumentasi config dan command diperbarui.
- Tidak ada sekret/kredensial yang ikut tercommit.
