package com.aincrad.launcher.world3d

import com.aincrad.launcher.domain.model.HiddenClass
import com.aincrad.launcher.ui.i18n.ln

/**
 * Cerita keenam penjaga Hidden Class. Mereka tampil sebagai warga biasa: obrolan ringan tentang pahlawan dan dewa,
 * lalu sebuah teka-teki yang hanya muncul lewat panah kecil samar. Jawaban yang tepat membuka ujian kelasnya.
 */
object HiddenTales {
    class Talk(val ask: String, val answer: String)
    /** Pertanyaan dengan tiga jawaban; [right] = jawaban yang tepat. */
    class Riddle(val text: String, val options: List<String>, val right: Int)
    class Tale(val hello: String, val talks: List<Talk>, val end: String, val riddle: Riddle, val reveal: String, val oath: Riddle, val closed: String)

    fun of(h: HiddenClass): Tale = when (h) {
        HiddenClass.ABYSSAL -> Tale(
            ln("\"Oh, kau. Angin dari kawah membawa banyak cerita hari ini. Mau duduk sebentar?\"", "\"Oh, you. The wind from the crater carries many stories today. Care to sit a while?\""),
            listOf(
                Talk(ln("Siapa pahlawan terkuat zaman dulu?", "Who was the strongest hero of old?"),
                    ln("\"Yang terkuat tidak pernah tercatat. Ia menguasai lebih dari satu jalan, lalu menghilang bersama malam. Orang hanya ingat zirahnya yang hitam.\"", "\"The strongest was never written down. He mastered more than one path, then vanished with the night. People only recall his black armour.\"")),
                Talk(ln("Kenapa gerhana ditakuti?", "Why do people fear the eclipse?"),
                    ln("\"Batara Rahu mencuri air kehidupan dan lehernya dipenggal. Kepalanya masih mengejar matahari sampai sekarang. Orang memukul lesung supaya ia pergi. Aku? Aku mendengarkan.\"", "\"Batara Rahu stole the water of life and lost his head for it. That head still chases the sun. People beat their mortars to drive him off. Me? I listen.\"")),
                Talk(ln("Apa yang kau cari di benteng ini?", "What are you looking for in this fortress?"),
                    ln("\"Dulu ada raja yang tumbang di sini. Aku hanya memastikan masih ada yang mengingat namanya.\"", "\"A king once fell here. I only make sure someone still remembers his name.\"")),
            ),
            ln("\"Terima kasih sudah menemani pengembara ini bicara. Jalanmu masih panjang.\"", "\"Thank you for keeping a wanderer company. Your road is still long.\""),
            Riddle(ln("Zarek menahan langkahmu. Suaranya berubah pelan.\n\"Tunggu. Cahaya yang terlalu terang membuat orang buta. Kalau satu-satunya jalan ke depan adalah kegelapan, apa yang kau lakukan?\"", "Zarek stops you. His voice drops low.\n\"Wait. Light that is too bright blinds people. If the only way forward is darkness, what do you do?\""),
                listOf(ln("Mencari obor", "Look for a torch"), ln("Berjalan bersamanya", "Walk with it"), ln("Berbalik pulang", "Turn back home")), 1),
            ln("Bayangannya bergerak sendiri. Untuk sesaat kau melihat zirah hitam di balik jubahnya.\n\"Aku Zarek, raja yang tumbang. Buktikan dirimu. Jangan ceritakan ini pada siapa pun.\"", "His shadow moves on its own. For a moment you see black armour under his cloak.\n\"I am Zarek, the Fallen Regent. Prove yourself. Speak of this to no one.\""),
            Riddle(ln("\"Takhta ini dibangun di atas gerhana. Saat kekuasaan memintamu melupakan siapa dirimu, apa jawabmu?\"", "\"This throne stands on an eclipse. When power asks you to forget who you are, what is your answer?\""),
                listOf(ln("Aku akan melupakannya", "I will forget"), ln("Kegelapan tunduk padaku, bukan sebaliknya", "Darkness bows to me, not the other way round"), ln("Aku akan mengembalikan takhtanya", "I will return the throne")), 1),
            ln("\"Mataku melihat ikatan lain di jiwamu. Gerhana hanya memilih yang masih kosong. Duduklah, kita bicara sebagai sesama pengembara.\"", "\"I see another bond in your soul. The eclipse only chooses the empty. Sit, let us talk as fellow wanderers.\""),
        )
        HiddenClass.AEGIS -> Tale(
            ln("\"Salam damai. Aku peziarah yang singgah menunggu fajar. Kau juga tidak bisa tidur?\"", "\"Peace be with you. I am a pilgrim waiting for dawn. You could not sleep either?\""),
            listOf(
                Talk(ln("Apa arti lambang matahari di kalungmu?", "What does the sun on your necklace mean?"),
                    ln("\"Surya Majapahit. Delapan sinar untuk delapan penjaga arah. Orang mengira itu lambang kekuasaan. Dulu itu janji untuk melindungi.\"", "\"The Surya of Majapahit. Eight rays for the eight guardians of the directions. People think it stands for power. It used to be a promise to protect.\"")),
                Talk(ln("Siapa yang kau doakan?", "Who do you pray for?"),
                    ln("\"Mereka yang berdiri paling depan. Nama penyerang ditulis di prasasti, nama pelindung hanya diingat oleh yang selamat.\"", "\"Those who stand in front. Attackers get their names on stone. Protectors are only remembered by those who lived.\"")),
                Talk(ln("Kenapa menunggu fajar?", "Why wait for dawn?"),
                    ln("\"Karena malam paling gelap sesaat sebelum matahari terbit. Seseorang harus tetap berdiri saat itu.\"", "\"Because the night is darkest just before sunrise. Someone must still be standing then.\"")),
            ),
            ln("\"Langit mulai pucat. Semoga langkahmu terang.\"", "\"The sky is turning pale. May your steps be bright.\""),
            Riddle(ln("Seraphina menggenggam kalungnya.\n\"Satu pertanyaan sebelum kau pergi. Kawanmu jatuh, musuh masih datang, dan perisaimu retak. Apa yang kau lakukan?\"", "Seraphina closes her hand around the necklace.\n\"One question before you go. Your friend is down, the enemy still comes, and your shield is cracked. What do you do?\""),
                listOf(ln("Membalas secepat mungkin", "Strike back as fast as I can"), ln("Mundur mengambil perisai baru", "Fall back for a new shield"), ln("Tetap berdiri di depannya", "Keep standing in front of them")), 2),
            ln("Cahaya tipis membentuk sepasang sayap di punggungnya, lalu hilang.\n\"Jadi masih ada yang menjawab begitu. Aku Seraphina, Penjaga Fajar. Maukah kau menyalakan lentera yang padam?\"", "Thin light shapes a pair of wings on her back, then fades.\n\"So someone still answers that way. I am Seraphina, the Dawn Sentinel. Will you relight the lanterns that went out?\""),
            Riddle(ln("\"Sumpah Fajar tidak bisa ditarik kembali. Untuk siapa perisaimu?\"", "\"The Dawn Oath cannot be taken back. Who is your shield for?\""),
                listOf(ln("Untuk yang berdiri di belakangku", "For those who stand behind me"), ln("Untuk namaku sendiri", "For my own name"), ln("Untuk yang membayar paling tinggi", "For the highest bidder")), 0),
            ln("\"Kau sudah mengucapkan sumpah lain. Aku tidak akan memintamu mengingkarinya. Semoga jalanmu tetap terang.\"", "\"You have already sworn another oath. I will not ask you to break it. May your road stay bright.\""),
        )
        HiddenClass.CHRONO -> Tale(
            ln("\"Sssh. Dua puluh tiga, dua puluh empat... Maaf, aku sedang menghitung ombak. Ada perlu?\"", "\"Shh. Twenty-three, twenty-four... Sorry, I was counting waves. Need something?\""),
            listOf(
                Talk(ln("Kenapa menghitung ombak?", "Why count the waves?"),
                    ln("\"Laut adalah jam tertua. Pasang datang tanpa pernah terlambat, sejak sebelum ada yang menamai detik.\"", "\"The sea is the oldest clock. The tide has never been late, since before anyone named the second.\"")),
                Talk(ln("Kau percaya ramalan Jayabaya?", "Do you believe Jayabaya's prophecies?"),
                    ln("\"Ramalan itu bukan tebakan. Raja Jayabaya hanya melihat panah yang sudah dilepas dan tahu di mana ia akan jatuh.\"", "\"They are not guesses. King Jayabaya simply saw an arrow already in flight and knew where it would land.\"")),
                Talk(ln("Alat apa yang kau pegang itu?", "What is that thing in your hand?"),
                    ln("\"Astrolab. Pelaut memakainya untuk tahu di mana mereka. Aku memakainya untuk tahu kapan.\"", "\"An astrolabe. Sailors use it to learn where they are. I use it to learn when.\"")),
            ),
            ln("\"Air mulai surut. Sampai bertemu kemarin.\"", "\"The tide is going out. See you yesterday.\""),
            Riddle(ln("Jarum astrolab di tangannya berhenti saat kau berbalik.\n\"Aneh. Jawab cepat: panahmu meleset satu detik yang lalu. Apa yang kau perbaiki?\"", "The needle of his astrolabe stops as you turn away.\n\"Strange. Quick: your arrow missed one second ago. What do you fix?\""),
                listOf(ln("Busurnya", "The bow"), ln("Detiknya", "The second"), ln("Sasarannya", "The target")), 1),
            ln("Ombak di belakangnya diam di udara selama satu tarikan napas.\n\"Aku Vaelen, Penjaga Pasang. Waktu baru saja melirikmu. Mari kita lihat apakah kau sanggup membalas tatapannya.\"", "The wave behind him hangs in the air for one breath.\n\"I am Vaelen, the Tidekeeper. Time just glanced at you. Let us see if you can look back.\""),
            Riddle(ln("\"Yang bisa memutar waktu selalu tergoda memperbaiki masa lalu. Kapan panah terpentingmu dilepas?\"", "\"Those who bend time are always tempted to fix the past. When is your most important arrow loosed?\""),
                listOf(ln("Kemarin", "Yesterday"), ln("Besok", "Tomorrow"), ln("Sekarang", "Now")), 2),
            ln("\"Jarumku tidak bergerak untukmu. Waktumu sudah diikat kelas lain. Tidak apa-apa, ombak tetap enak dihitung berdua.\"", "\"My needle does not move for you. Your time is bound to another path. Never mind, waves are still nice to count together.\""),
        )
        HiddenClass.NIGHTFALL -> Tale(
            ln("\"...Kau bisa melihatku? Kebanyakan orang berjalan melewatiku begitu saja.\"", "\"...You can see me? Most people walk right past.\""),
            listOf(
                Talk(ln("Kenapa berdiri di tempat sepi?", "Why stand somewhere so quiet?"),
                    ln("\"Kabut lebih jujur daripada manusia. Ia tidak pernah berpura-pura menjadi sesuatu yang padat.\"", "\"Mist is more honest than people. It never pretends to be solid.\"")),
                Talk(ln("Kau pernah mendengar keris Mpu Gandring?", "Have you heard of Mpu Gandring's keris?"),
                    ln("\"Keris yang belum selesai, lalu membunuh tujuh orang. Orang menyalahkan bilahnya. Bilah tidak pernah memilih, tangan yang memilih.\"", "\"An unfinished keris that killed seven. People blame the blade. A blade never chooses. The hand does.\"")),
                Talk(ln("Apa pekerjaanmu?", "What is it you do?"),
                    ln("\"Mencoret nama. Jangan khawatir, namamu belum ada di daftar siapa pun. Aku sudah memeriksa.\"", "\"I cross out names. Do not worry, yours is on nobody's list. I checked.\"")),
            ),
            ln("\"Lupakan wajahku. Itu lebih aman untuk kita berdua.\"", "\"Forget my face. It is safer for us both.\""),
            Riddle(ln("Suaranya datang dari belakangmu, padahal ia tidak bergerak.\n\"Langkahmu ringan. Katakan, apa senjata terbaik seorang algojo?\"", "The voice comes from behind you, though she never moved.\n\"Your steps are light. Tell me, what is an executioner's best weapon?\""),
                listOf(ln("Racun", "Poison"), ln("Kecepatan", "Speed"), ln("Tidak pernah ada di sana", "Never having been there")), 2),
            ln("Kabut menebal. Dua sosok yang sama persis berdiri di kiri dan kananmu.\n\"Kuroe, Kabut Sunyi. Daftarku panjang dan tanganku hanya dua. Mau meminjamkan tanganmu?\"", "The mist thickens. Two identical figures stand to your left and right.\n\"Kuroe, the Silent Mist. My list is long and I have only two hands. Will you lend me yours?\""),
            Riddle(ln("\"Setelah ini bayanganmu bukan lagi milikmu sendiri. Siapa yang boleh menulis nama di daftarmu?\"", "\"After this your shadow is no longer yours alone. Who may write names on your list?\""),
                listOf(ln("Hanya aku sendiri", "Only I may"), ln("Siapa pun yang membayar", "Anyone who pays"), ln("Kemarahanku", "My anger")), 0),
            ln("\"Bayanganmu sudah ada pemiliknya. Aku tidak berebut. Pergilah sebelum kabut naik.\"", "\"Your shadow already has an owner. I do not compete. Go, before the mist rises.\""),
        )
        HiddenClass.WEAVER -> Tale(
            ln("\"Hati-hati, jangan injak naskah itu! Ah, sudahlah, itu salinan yang salah. Ada yang bisa kubantu?\"", "\"Careful, do not step on that manuscript! Ah, never mind, it was a bad copy. Can I help you?\""),
            listOf(
                Talk(ln("Naskah apa yang kau salin?", "What are you copying?"),
                    ln("\"Peta langit tujuh lapis. Anehnya, setiap kali selesai kusalin, jumlah lapisnya bertambah satu.\"", "\"A map of the seven heavens. Oddly, each time I finish a copy there is one more layer.\"")),
                Talk(ln("Apa beda wayang dan bayangannya?", "How is a puppet different from its shadow?"),
                    ln("\"Penonton melihat bayangan, dalang melihat wayangnya. Aku penasaran siapa yang sedang melihat kita.\"", "\"The audience sees the shadow, the dalang sees the puppet. I wonder who is watching us.\"")),
                Talk(ln("Kau tidak takut Batara Kala?", "Are you not afraid of Batara Kala?"),
                    ln("\"Ia menelan waktu. Aku hanya menyelipkan pembatas buku di antara halamannya.\"", "\"He swallows time. I merely slip a bookmark between its pages.\"")),
            ),
            ln("\"Kalau kau menemukan halaman yang terbang, tolong kembalikan. Hurufnya suka kabur.\"", "\"If you find a flying page, please return it. The letters tend to run off.\""),
            Riddle(ln("Setetes tinta jatuh dari penanya dan tidak pernah sampai ke lantai.\n\"Menarik, kau juga melihatnya. Ada pintu tanpa dinding. Apa yang ada di baliknya?\"", "A drop of ink falls from his pen and never reaches the floor.\n\"Interesting, you see it too. There is a door with no wall. What lies behind it?\""),
                listOf(ln("Tidak ada apa-apa", "Nothing at all"), ln("Apa pun yang kutenun di sana", "Whatever I weave there"), ln("Jalan pulang", "The way home")), 1),
            ln("Halaman-halaman di sekitarnya terangkat dan menyusun lingkaran bintang.\n\"Aldric, Cendekia Celah. Sudah lama aku mencari orang yang melihat benangnya, bukan hanya kainnya.\"", "The pages around him rise and form a ring of stars.\n\"Aldric, the Rift Scholar. I have long searched for someone who sees the threads and not just the cloth.\""),
            Riddle(ln("\"Membuka celah itu mudah. Yang sulit menutupnya. Apa yang harus selalu kau ingat?\"", "\"Opening a rift is easy. Closing it is hard. What must you always remember?\""),
                listOf(ln("Jalan menuju kekuatan berikutnya", "The road to the next power"), ln("Dunia tempat aku berasal", "The world I came from"), ln("Mantra terpanjang", "The longest spell")), 1),
            ln("\"Benangmu sudah ditenun ke pola lain. Membongkarnya akan merusak kainnya. Mau teh saja?\"", "\"Your thread is already woven into another pattern. Pulling it out would ruin the cloth. Tea instead?\""),
        )
        HiddenClass.VALKYRIE -> Tale(
            ln("\"Dengar? Angin di Saranjana tidak pernah datang dari arah yang sama dua kali.\"", "\"Hear that? The wind in Saranjana never comes from the same direction twice.\""),
            listOf(
                Talk(ln("Apa yang dijaga penjaga angin?", "What does a wind keeper keep?"),
                    ln("\"Pintu. Di atas sana ada kahyangan, dan angin adalah satu-satunya yang boleh lewat tanpa izin.\"", "\"A door. The heavens are up there, and only the wind may pass without leave.\"")),
                Talk(ln("Ceritakan tentang Srikandi", "Tell me about Srikandi"),
                    ln("\"Ia maju ke Kurusetra saat para ksatria ragu. Panahnya menjatuhkan Resi Bisma yang tidak bisa dikalahkan siapa pun. Keraguan tidak pernah memenangkan perang.\"", "\"She rode onto Kurukshetra while the warriors hesitated. Her arrows felled Bhishma, whom no one could defeat. Hesitation never won a war.\"")),
                Talk(ln("Kau pernah terbang?", "Have you ever flown?"),
                    ln("\"Sekali. Jatuhnya lebih berkesan. Dari situlah petir belajar caranya turun.\"", "\"Once. The fall was more memorable. That is where lightning learned how to come down.\"")),
            ),
            ln("\"Anginnya berubah lagi. Pergilah selagi ia mendukungmu.\"", "\"The wind is changing again. Go while it is with you.\""),
            Riddle(ln("Angin berhenti seluruhnya. Freya menatapmu lama.\n\"Langit menutup pintunya di depan wajahmu. Apa yang kau lakukan?\"", "The wind stops entirely. Freya studies you for a long time.\n\"The sky shuts its door in your face. What do you do?\""),
                listOf(ln("Mendobraknya", "Break it down"), ln("Mengetuk dengan sopan", "Knock politely"), ln("Menunggu sampai dibuka", "Wait until it opens")), 0),
            ln("Petir emas menyambar tanah di antara kalian tanpa suara.\n\"Ha! Aku Freya, Pemecah Langit. Sudah berabad-abad tidak ada yang menjawab secepat itu. Tunjukkan bahwa tanganmu secepat mulutmu.\"", "Golden lightning strikes the ground between you without a sound.\n\"Ha! I am Freya, the Skybreaker. No one has answered that fast in centuries. Show me your hands are as quick as your tongue.\""),
            Riddle(ln("\"Dua bilah, satu gagang. Saat badai datang, mana yang kau percaya?\"", "\"Two blades, one grip. When the storm comes, which do you trust?\""),
                listOf(ln("Bilah perak", "The silver blade"), ln("Bilah emas", "The gold blade"), ln("Tangan yang memegangnya", "The hand that holds them")), 2),
            ln("\"Kau sudah punya sayap sendiri, hanya bentuknya lain. Langit tidak memberi dua pasang.\"", "\"You already have wings, just of another shape. The sky does not hand out two pairs.\""),
        )
    }
}
