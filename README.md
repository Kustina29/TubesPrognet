# TubesPrognet | Pemantauan Ruang Belajar Kampus

Sistem pemantauan ruang belajar kampus berbasis socket TCP. Mahasiswa masuk menggunakan NIM dan nama, melihat ketersediaan ruang, serta mengajukan penggunaan ruang. Server mengirim perubahan status ke semua mahasiswa yang sedang terhubung dan sudah masuk.

## Menjalankan demo

Gunakan JDK 17 atau lebih baru. Buka CMD di folder `TubesPrognet` untuk kompilasi dan menjalankan server.

~~~cmd
javac --release 17 -encoding UTF-8 -d build src\Clientserver\Client.java src\Clientserver\Server.java src\Clientserver\MessageStream.java src\Clientserver\RoomSession.java src\Clientserver\RoomDirectory.java
java -cp build Server
~~~

Buka dua CMD lagi di folder yang sama. Jalankan satu klien di setiap jendela.

~~~cmd
java -cp build Client
~~~

Setelah muncul pesan `SIAP` di kedua klien, ketik perintah berikut satu per satu.

| Klien | Perintah | Hasil |
| --- | --- | --- |
| A | `MASUK 231001 Zahra` | Server membalas `OK MASUK 231001 Zahra`. |
| B | `MASUK 231002 Nana` | Server membalas `OK MASUK 231002 Nana`. |
| A | `PAKAI R101` | Kedua klien langsung menerima `STATUS R101 SEDANG_DIGUNAKAN`. |
| B | `DAFTAR` | R101 sedang digunakan. R102 dan R103 masih tersedia. |
| B | `PAKAI R102` | Kedua klien menerima pembaruan bahwa R102 sedang digunakan. |
| B | `LEPAS R101` | Server membalas `ERROR BUKAN_PEMAKAI_RUANG`. |
| A | `LEPAS R101` | Kedua klien menerima `STATUS R101 TERSEDIA`. |
| B | `LEPAS R102` | Kedua klien menerima `STATUS R102 TERSEDIA`. |

Ketik `KELUAR` untuk menutup klien. Tekan `Ctrl+C` pada CMD server setelah demo selesai.

## Identitas dan status ruang

NIM memakai huruf A–Z dan angka. Satu NIM dapat aktif pada satu koneksi. Pada login pertama server mencatat pasangan NIM dan nama untuk demo. Nama, NIM, dan status ruang disimpan di memori sampai server ditutup.

Ruang tetap tercatat sedang digunakan jika pemakainya keluar atau koneksinya putus. Pemakai dapat masuk kembali dengan NIM dan nama yang sama, lalu melepaskan ruang.

## Socket, stream, dan multithreading

- `Server` mempertahankan koneksi TCP di port `5000` dan membuat sesi untuk tiap klien.
- `MessageStream` membaca dan menulis pesan UTF-8 per baris. Klien membaca pesan server sambil menunggu pengguna mengetik perintah.
- `RoomDirectory` menyimpan status bersama. Pengecekan dan perubahan status dikerjakan dalam satu operasi supaya dua pengajuan pada ruang yang sama hanya bisa menghasilkan satu pemakai. Setiap perubahan masuk ke antrean keluaran klien dalam urutan yang sama.
