package com.example.data.model

data class SniRegulation(
    val code: String,
    val title: String,
    val category: String,
    val year: Int,
    val summary: String,
    val keyParameters: List<Pair<String, String>>,
    val formulas: List<String>,
    val complianceNotes: String
)

data class SteelProfile(
    val id: String,
    val name: String,
    val family: String, // "WF", "H-BEAM", "CNP"
    val dMm: Double,
    val bfMm: Double,
    val twMm: Double,
    val tfMm: Double,
    val areaCm2: Double,
    val weightKgPerM: Double,
    val ixCm4: Double,
    val iyCm4: Double,
    val zxCm3: Double,
    val rxCm: Double,
    val ryCm: Double
)

data class SteelGrade(
    val code: String,
    val fyMpa: Double,
    val fuMpa: Double,
    val description: String
)

data class SeismicZoneSpec(
    val code: String,
    val label: String,
    val systemRequired: String,
    val rFactor: Double,
    val maxStirrupSpacingRatio: String,
    val description: String
)

object IndonesianEngineeringStandards {

    val regulations: List<SniRegulation> = listOf(
        SniRegulation(
            code = "SNI 2847:2019",
            title = "Persyaratan Beton Struktural untuk Bangunan Gedung",
            category = "Struktur Beton",
            year = 2019,
            summary = "Acuan utama perencanaan struktur beton bertulang di Indonesia menggantikan SNI 2847:2013 (berbasis ACI 318-14/19).",
            keyParameters = listOf(
                "Faktor reduksi lentur (φ)" to "0,90 (terkendali tarik εt ≥ 0,005)",
                "Faktor reduksi geser & torsi (φ)" to "0,75",
                "Faktor reduksi tekan aksial sengkang (φ)" to "0,65",
                "Mutu beton struktural minimum (fc')" to "17 MPa (21 MPa untuk SRPMK)",
                "Selimut beton balok/kolom eksterior" to "40 mm (interior: 40 mm / pelat: 20 mm)",
                "Rasio tulangan minimum balok (ρmin)" to "max(0,25√fc'/fy ; 1,4/fy)"
            ),
            formulas = listOf(
                "Kombinasi Beban Utama: U = 1,2 D + 1,6 L",
                "Kapasitas Lentur: φMn = φ · As · fy · (d - a/2), a = (As·fy)/(0,85·fc'·b)",
                "Kapasitas Geser Beton: Vc = 0,17 · λ · √fc' · bw · d",
                "Kapasitas Geser Tulangan: Vs = (Av · fyt · d) / s"
            ),
            complianceNotes = "Untuk zona gempa KDS D–F wajib menerapkan pendetailan SRPMK (Pasal 18) dengan spasi sengkang sendi plastis ≤ min(d/4, 6db, 150 mm)."
        ),
        SniRegulation(
            code = "SNI 1729:2020",
            title = "Spesifikasi untuk Bangunan Gedung Baja Struktural",
            category = "Struktur Baja",
            year = 2020,
            summary = "Standar perencanaan elemen baja struktural menggunakan metode DFBT (LRFD) dan DKT (ASD) mengacu pada AISC 360-16.",
            keyParameters = listOf(
                "Modulus elastisitas baja (E)" to "200.000 MPa",
                "Faktor tahanan lentur (φb)" to "0,90 (DFBT/LRFD)",
                "Faktor tahanan tekan (φc)" to "0,90 (DFBT/LRFD)",
                "Faktor tahanan geser profil gilas (φv)" to "1,00 (jika h/tw ≤ 2,24√(E/Fy))",
                "Batas kelangsingan tekan (KL/r)" to "Maksimum 200",
                "Batas lendutan izin balok lantai" to "L / 360 (beban hidup)"
            ),
            formulas = listOf(
                "Momen Plastis: Mp = Fy · Zx",
                "Geser Nominal: Vn = 0,6 · Fy · Aw · Cv1",
                "Tekuk Lentur Kolom: Fcr = [0,658^(Fy/Fe)]·Fy (jika KL/r ≤ 4,71√(E/Fy))",
                "Tegangan Tekuk Elastis Euler: Fe = π² · E / (KL/r)²"
            ),
            complianceNotes = "Wajib memeriksa tekuk lokal pelat sayap/badan (kompak vs non-kompak) serta Tekuk Torsi Lateral (LTB) sesuai panjang tak terkekang Lb."
        ),
        SniRegulation(
            code = "SNI 1726:2019",
            title = "Tata Cara Perencanaan Ketahanan Gempa untuk Struktur Bangunan Gedung & Nongedung",
            category = "Gempa & Seismik",
            year = 2019,
            summary = "Mengatur penentuan Kategori Desain Seismik (KDS A–F), kelas situs tanah (SA–SF), faktor keutamaan gempa (Ie), dan sistem pemikul gaya seismik.",
            keyParameters = listOf(
                "Faktor Keutamaan Hunian/Kantor (Ie)" to "1,0 (Kategori Risiko II)",
                "Faktor Keutamaan Sekolah/RS (Ie)" to "1,25 – 1,50 (Kategori Risiko III–IV)",
                "Koefisien Modifikasi Respons SRPMK (R)" to "8,0 (Beton) / 8,0 (Rangka Baja Khusus)",
                "Koefisien Modifikasi Respons SRPMM (R)" to "5,0 (Beton Menengah)",
                "Simpangan antar lantai izin (Δa)" to "0,020 · hsx (Kategori Risiko I–II)"
            ),
            formulas = listOf(
                "Gaya Geser Dasar Seismik: V = Cs · W",
                "Koefisien Respons Seismik: Cs = SDS / (R / Ie)",
                "Kombinasi Beban Gempa: U = (1,2 + 0,2·SDS)D + 1,0E + L"
            ),
            complianceNotes = "Sebagian besar wilayah Jawa, Sumatra, Sulawesi, dan Bali berada pada KDS D sehingga mewajibkan sistem SRPMK."
        ),
        SniRegulation(
            code = "SNI 1727:2020",
            title = "Beban Desain Minimum dan Kriteria Terkait untuk Bangunan Gedung dan Struktur Lain",
            category = "Pembebanan",
            year = 2020,
            summary = "Menetapkan beban mati komponen bangunan, beban hidup minimum berdasarkan fungsi ruang, beban hujan, serta beban angin dasar.",
            keyParameters = listOf(
                "Berat jenis beton bertulang" to "24 kN/m³ (2.400 kg/m³)",
                "Berat jenis baja struktural" to "78,5 kN/m³ (7.850 kg/m³)",
                "Beban hidup rumah tinggal" to "1,92 kN/m² (≈ 200 kg/m²)",
                "Beban hidup perkantoran" to "2,40 kN/m² (koridor lantai atas: 3,83 kN/m²)",
                "Beban hidup ruang pertemuan/aula" to "4,79 kN/m²",
                "Beban hidup atap datar/miring" to "0,96 kN/m²"
            ),
            formulas = listOf(
                "Kombinasi 1: 1,4 D",
                "Kombinasi 2: 1,2 D + 1,6 L + 0,5 (Lr atau R)",
                "Kombinasi 3: 1,2 D + 1,6 (Lr atau R) + (L atau 0,5 W)"
            ),
            complianceNotes = "Reduksi beban hidup diizinkan untuk elemen dengan luas tributari A_T ≥ 37,16 m² sesuai Pasal 4.7."
        ),
        SniRegulation(
            code = "SNI 8460:2017",
            title = "Persyaratan Perancangan Geoteknik",
            category = "Geoteknik & Pondasi",
            year = 2017,
            summary = "Pedoman penyelidikan tanah (SPT/CPT), analisis daya dukung pondasi dangkal & dalam, stabilitas lereng, serta dinding penahan tanah.",
            keyParameters = listOf(
                "Faktor Keamanan Daya Dukung Pondasi Dangkal" to "FK ≥ 3,0 (kondisi beban tetap)",
                "Faktor Keamanan Pondasi Tiang Tekan" to "FK ≥ 2,5 (ujung + selimut)",
                "Kedalaman minimum pondasi telapak" to "≥ 1,0 m dari muka tanah (bebas gerusan)",
                "Batas penurunan total bangunan" to "≤ 25 mm (pondasi terpisah)"
            ),
            formulas = listOf(
                "Daya Dukung Izin Tanah: q_ijin = q_ult / FK",
                "Tegangan Kontak Telapak: q_max = P/A ± M/W ≤ q_ijin"
            ),
            complianceNotes = "Gedung ≥ 4 lantai wajib melakukan pengujian SPT/Sondir minimal 2 titik hingga tanah keras (NSPT ≥ 50 atau qc ≥ 150 kg/cm²)."
        ),
        SniRegulation(
            code = "PP No. 16 Tahun 2021",
            title = "Peraturan Pelaksanaan UU No. 28/2002 tentang Bangunan Gedung (PBG & SLF)",
            category = "Regulasi & Perizinan",
            year = 2021,
            summary = "Menggantikan IMB menjadi Persetujuan Bangunan Gedung (PBG) dan mengatur Sertifikat Laik Fungsi (SLF) serta intensitas ruang (KDB, KLB, GSB, KDH).",
            keyParameters = listOf(
                "KDB (Koefisien Dasar Bangunan)" to "Umumnya 40% – 60% luas lahan (sesuai RDTR)",
                "KDH (Koefisien Daerah Hijau)" to "Minimal 10% – 20% lahan resapan air",
                "Masa berlaku SLF Rumah Tinggal" to "20 tahun (Non-Rumah Tinggal: 5 tahun)",
                "Syarat Teknis PBG" to "Dokumen arsitektur, struktur (perhitungan SNI), dan MEP"
            ),
            formulas = listOf(
                "KDB (%) = (Luas Lantai Dasar / Luas Lahan) × 100%",
                "KLB = Total Luas Seluruh Lantai / Luas Lahan"
            ),
            complianceNotes = "Pengajuan PBG dilakukan melalui SIMBG dengan melampirkan perhitungan struktur bertanda tangan Tenaga Ahli bersertifikat SKK."
        ),
        SniRegulation(
            code = "Permen PUPR No. 8/2023",
            title = "Pedoman Penyusunan Perkiraan Biaya Pekerjaan Konstruksi (AHSP)",
            category = "Biaya & RAB",
            year = 2023,
            summary = "Standar koefisien tenaga kerja, bahan, dan peralatan untuk penyusunan Analisis Harga Satuan Pekerjaan (AHSP) dan RAB bangunan gedung/sipil.",
            keyParameters = listOf(
                "Beton mutu fc' 25 MPa (K-300) per m³" to "Semen 413 kg, Pasir 681 kg, Split 1021 kg",
                "Pembesian 100 kg besi beton" to "Besi 105 kg (waste 5%), Kawat beton 1,5 kg",
                "Bekisting balok/kolom per m²" to "Multiplek 12mm 0,35 lbr, Kayu kaso, Minyak bekisting",
                "Overhead & Profit Kontraktor" to "Maksimal 10% – 15% dari harga dasar"
            ),
            formulas = listOf(
                "Harga Satuan Pekerjaan = ∑(Koefisien × Harga Dasar) × (1 + Profit)",
                "Total RAB = ∑(Volume Pekerjaan × HSP) + PPN 11%"
            ),
            complianceNotes = "Harga satuan dasar material wajib disesuaikan dengan Indeks Kemahalan Konstruksi (IKK) kabupaten/kota lokasi proyek."
        )
    )

    val steelProfiles: List<SteelProfile> = listOf(
        SteelProfile("wf_150_75", "WF 150×75×5×7", "WF", 150.0, 75.0, 5.0, 7.0, 17.85, 14.0, 666.0, 49.5, 95.8, 6.11, 1.66),
        SteelProfile("wf_200_100", "WF 200×100×5.5×8", "WF", 200.0, 100.0, 5.5, 8.0, 27.16, 21.3, 1840.0, 134.0, 198.0, 8.23, 2.22),
        SteelProfile("wf_250_125", "WF 250×125×6×9", "WF", 250.0, 125.0, 6.0, 9.0, 37.66, 29.6, 4050.0, 294.0, 350.0, 10.4, 2.79),
        SteelProfile("wf_300_150", "WF 300×150×6.5×9", "WF", 300.0, 150.0, 6.5, 9.0, 46.78, 36.7, 7210.0, 508.0, 520.0, 12.4, 3.29),
        SteelProfile("wf_350_175", "WF 350×175×7×11", "WF", 350.0, 175.0, 7.0, 11.0, 63.14, 49.6, 13600.0, 984.0, 845.0, 14.7, 3.95),
        SteelProfile("wf_400_200", "WF 400×200×8×13", "WF", 400.0, 200.0, 8.0, 13.0, 84.12, 66.0, 23700.0, 1740.0, 1280.0, 16.8, 4.55),
        SteelProfile("hb_200_200", "H-Beam 200×200×8×12", "H-BEAM", 200.0, 200.0, 8.0, 12.0, 63.53, 49.9, 4720.0, 1600.0, 515.0, 8.62, 5.02),
        SteelProfile("hb_250_250", "H-Beam 250×250×9×14", "H-BEAM", 250.0, 250.0, 9.0, 14.0, 92.18, 72.4, 10800.0, 3650.0, 945.0, 10.8, 6.29),
        SteelProfile("hb_300_300", "H-Beam 300×300×10×15", "H-BEAM", 300.0, 300.0, 10.0, 15.0, 119.8, 94.0, 20400.0, 6750.0, 1480.0, 13.1, 7.51),
        SteelProfile("cnp_150_65", "CNP 150×65×20×3.2", "CNP", 150.0, 65.0, 3.2, 3.2, 9.57, 7.51, 332.0, 54.0, 48.0, 5.89, 2.38)
    )

    val steelGrades: List<SteelGrade> = listOf(
        SteelGrade("BJ 34", 210.0, 340.0, "Baja struktural ringan SNI 03-1729"),
        SteelGrade("BJ 37", 240.0, 370.0, "Baja struktural umum paling populer di Indonesia"),
        SteelGrade("BJ 41", 250.0, 410.0, "Baja struktural gedung bertingkat & gudang"),
        SteelGrade("BJ 50", 290.0, 500.0, "Baja mutu tinggi untuk bentang lebar"),
        SteelGrade("BJ 55", 410.0, 550.0, "Baja tegangan tinggi jembatan & menara")
    )

    val seismicZones: List<SeismicZoneSpec> = listOf(
        SeismicZoneSpec("KDS_A", "KDS A (Rendah)", "SRPMB (Biasa)", 3.0, "s ≤ d/2", "Wilayah kegempaan sangat rendah (sebagian Kalimantan)"),
        SeismicZoneSpec("KDS_B", "KDS B (Rendah-Menengah)", "SRPMB (Biasa)", 3.0, "s ≤ d/2", "Wilayah kegempaan rendah"),
        SeismicZoneSpec("KDS_C", "KDS C (Menengah)", "SRPMM (Menengah)", 5.0, "s ≤ min(d/4, 8db, 200mm)", "Wilayah kegempaan sedang (Riau, sebagian Sumatera)"),
        SeismicZoneSpec("KDS_D", "KDS D (Tinggi)", "SRPMK (Khusus)", 8.0, "s ≤ min(d/4, 6db, 150mm)", "Sebagian besar Pulau Jawa, Bali, Sumatera Barat, Sulawesi"),
        SeismicZoneSpec("KDS_E", "KDS E (Sangat Tinggi)", "SRPMK (Khusus)", 8.0, "s ≤ min(d/4, 6db, 150mm)", "Zona dekat sesar aktif utama (Palu, Aceh, Padang)")
    )

    val defaultMaterialsCatalog: List<Triple<String, String, Triple<String, String, Pair<Double, Double>>>> = listOf(
        // code, name, (category, unit, (unitPriceIdr, carbonKgPerUnit))
        Triple("MAT-BTN-K225", "Beton Ready Mix K-225 (fc' 18,7 MPa)", Triple("BETON", "m³", 920_000.0 to 275.0)),
        Triple("MAT-BTN-K250", "Beton Ready Mix K-250 (fc' 20,7 MPa)", Triple("BETON", "m³", 965_000.0 to 290.0)),
        Triple("MAT-BTN-K300", "Beton Ready Mix K-300 (fc' 24,9 MPa)", Triple("BETON", "m³", 1_050_000.0 to 315.0)),
        Triple("MAT-BTN-K350", "Beton Ready Mix K-350 (fc' 29,0 MPa)", Triple("BETON", "m³", 1_160_000.0 to 345.0)),
        Triple("MAT-TLG-BJTP", "Besi Beton Polos Ø10/Ø12 SNI (BJTP 280)", Triple("TULANGAN", "kg", 14_200.0 to 1.85)),
        Triple("MAT-TLG-BJTS", "Besi Beton Ulir D13–D25 SNI (BJTS 420B)", Triple("TULANGAN", "kg", 15_400.0 to 1.92)),
        Triple("MAT-BJ-WF37", "Baja Profil WF / H-Beam BJ 37 SNI", Triple("BAJA", "kg", 19_800.0 to 2.15)),
        Triple("MAT-BJ-WF41", "Baja Profil WF / H-Beam BJ 41 SNI", Triple("BAJA", "kg", 21_500.0 to 2.25)),
        Triple("MAT-BJ-RG75", "Baja Ringan Kanal C75.75 AZ100 SNI", Triple("BAJA", "m'", 24_500.0 to 1.40)),
        Triple("MAT-DND-BMR", "Pasangan Bata Merah Press + Plester Aci", Triple("DINDING", "m²", 235_000.0 to 42.0)),
        Triple("MAT-DND-HBL", "Bata Ringan Hebel AAC 10cm + Mortar", Triple("DINDING", "m²", 198_000.0 to 24.5)),
        Triple("MAT-DND-BTK", "Pasangan Batako Semen + Plester Aci", Triple("DINDING", "m²", 168_000.0 to 31.0)),
        Triple("MAT-FIN-BKS", "Bekisting Balok/Kolom Multiplex 12mm (2x pakai)", Triple("FINISHING", "m²", 185_000.0 to 12.5)),
        Triple("MAT-UPH-STR", "Upah Tenaga Kerja Struktur (Mandor+Tukang+Pekerja)", Triple("UPAH", "HOK", 175_000.0 to 0.0))
    )
}
