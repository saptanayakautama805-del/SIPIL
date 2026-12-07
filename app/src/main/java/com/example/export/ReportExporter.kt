package com.example.export

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.core.Formatters
import com.example.data.local.CalculationEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.TransactionEntity
import com.example.domain.FullBuildingDesignResult
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object ReportExporter {

    private fun exportsDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun toFileUri(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun shareFile(context: Context, uri: Uri, mimeType: String, chooserTitle: String): Boolean {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(chooser)
            true
        }.getOrElse {
            android.widget.Toast.makeText(
                context,
                "File berhasil disimpan di cache ekspor. Tidak ada aplikasi pembuka yang terpasang.",
                android.widget.Toast.LENGTH_LONG
            ).show()
            false
        }
    }

    fun exportCalculationPdf(
        context: Context,
        title: String,
        sniReference: String,
        status: String,
        safetyRatio: Double,
        steps: List<Pair<String, String>>,
        recommendation: String,
        estimatedCostIdr: Double
    ): Uri {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 72dpi
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val headerPaint = Paint().apply {
            color = Color.parseColor("#134074")
            style = Paint.Style.FILL
        }
        canvas.drawRect(0f, 0f, 595f, 92f, headerPaint)

        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subPaint = Paint().apply {
            color = Color.parseColor("#D6E4FF")
            textSize = 11f
            isAntiAlias = true
        }
        canvas.drawText("SIPILNUSA — LAPORAN PERHITUNGAN STRUKTUR SNI", 36f, 40f, titlePaint)
        canvas.drawText("Standar Acuan: $sniReference  |  Dicetak: ${Formatters.formatDateTime(System.currentTimeMillis())}", 36f, 66f, subPaint)

        val bodyBold = Paint().apply {
            color = Color.parseColor("#0F172A")
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyText = Paint().apply {
            color = Color.parseColor("#334155")
            textSize = 11f
            isAntiAlias = true
        }
        val statusColor = when (status) {
            "AMAN" -> Color.parseColor("#0F766E")
            "PERHATIAN" -> Color.parseColor("#B45309")
            else -> Color.parseColor("#BA1A1A")
        }
        val badgePaint = Paint().apply {
            color = statusColor
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        var y = 128f
        canvas.drawText("Elemen Struktur: $title", 36f, y, bodyBold)
        y += 22f
        canvas.drawText("Status Keamanan: $status (Rasio Kapasitas: ${Formatters.formatDecimal(safetyRatio * 100, 1)}%)", 36f, y, badgePaint)
        y += 22f
        canvas.drawText("Rekomendasi Detail: $recommendation", 36f, y, bodyText)
        y += 20f
        canvas.drawText("Estimasi Biaya Material Elemen: ${Formatters.formatIdr(estimatedCostIdr)}", 36f, y, bodyBold)
        y += 28f

        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1.2f
        }
        canvas.drawLine(36f, y, 559f, y, linePaint)
        y += 24f

        canvas.drawText("RINCIAN TAHAPAN KALKULASI TEKNIS", 36f, y, bodyBold)
        y += 22f

        steps.forEach { (stepTitle, stepBody) ->
            canvas.drawText(stepTitle, 36f, y, bodyBold)
            y += 16f
            // Wrap long line manually around 78 chars
            val chunks = stepBody.chunked(78)
            chunks.forEach { line ->
                canvas.drawText(line, 44f, y, bodyText)
                y += 15f
            }
            y += 10f
        }

        val footerPaint = Paint().apply {
            color = Color.parseColor("#64748B")
            textSize = 9.5f
            isAntiAlias = true
        }
        canvas.drawLine(36f, 790f, 559f, 790f, linePaint)
        canvas.drawText("Dihasilkan otomatis oleh SipilNusa Engineering Suite • Verifikasi akhir oleh Tenaga Ahli SKK", 36f, 810f, footerPaint)

        doc.finishPage(page)
        val outFile = File(exportsDir(context), "SipilNusa_Struktur_${System.currentTimeMillis()}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return toFileUri(context, outFile)
    }

    fun exportFinancialPdf(
        context: Context,
        project: ProjectEntity?,
        transactions: List<TransactionEntity>,
        calculations: List<CalculationEntity>
    ): Uri {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val headerPaint = Paint().apply { color = Color.parseColor("#134074") }
        canvas.drawRect(0f, 0f, 595f, 88f, headerPaint)

        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subPaint = Paint().apply { color = Color.parseColor("#D6E4FF"); textSize = 11f; isAntiAlias = true }
        canvas.drawText("LAPORAN KEUANGAN & RAB PROYEK KONSTRUKSI", 36f, 38f, titlePaint)
        canvas.drawText("Proyek: ${project?.name ?: "Semua Proyek"}  |  Tanggal: ${Formatters.formatDate(System.currentTimeMillis())}", 36f, 62f, subPaint)

        val bold = Paint().apply { color = Color.parseColor("#0F172A"); textSize = 12f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val text = Paint().apply { color = Color.parseColor("#334155"); textSize = 10.5f; isAntiAlias = true }
        val linePaint = Paint().apply { color = Color.parseColor("#CBD5E1"); strokeWidth = 1f }

        val totalIncome = transactions.filter { it.txType == "INCOME" }.sumOf { it.amountIdr }
        val totalExpense = transactions.filter { it.txType == "EXPENSE" }.sumOf { it.amountIdr }
        val totalRab = (project?.budgetPlanIdr ?: 0.0).takeIf { it > 0 } ?: calculations.sumOf { it.estimatedCostIdr }
        val remaining = totalRab - totalExpense

        var y = 120f
        canvas.drawText("RINGKASAN ANGGARAN & ARUS KAS", 36f, y, bold); y += 20f
        canvas.drawText("• Total Rencana Anggaran (RAB) : ${Formatters.formatIdr(totalRab)}", 40f, y, text); y += 16f
        canvas.drawText("• Total Pemasukan / Termin     : ${Formatters.formatIdr(totalIncome)}", 40f, y, text); y += 16f
        canvas.drawText("• Total Pengeluaran Aktual     : ${Formatters.formatIdr(totalExpense)}", 40f, y, text); y += 16f
        canvas.drawText("• Sisa Anggaran terhadap RAB   : ${Formatters.formatIdr(remaining)}", 40f, y, bold); y += 24f

        canvas.drawLine(36f, y, 559f, y, linePaint); y += 20f
        canvas.drawText("DAFTAR TRANSAKSI KEUANGAN (MAKS 20 TERBARU)", 36f, y, bold); y += 18f

        transactions.take(20).forEachIndexed { idx, tx ->
            val sign = if (tx.txType == "INCOME") "+" else "-"
            val row = "${idx + 1}. [${Formatters.formatDate(tx.dateEpochMs)}] ${tx.title.take(28)} (${tx.category})"
            canvas.drawText(row, 36f, y, text)
            canvas.drawText("$sign ${Formatters.formatIdr(tx.amountIdr)}", 410f, y, text)
            y += 16f
            if (y > 770f) return@forEachIndexed
        }

        doc.finishPage(page)
        val outFile = File(exportsDir(context), "SipilNusa_Keuangan_${System.currentTimeMillis()}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return toFileUri(context, outFile)
    }

    /**
     * Generates a genuine OOXML .xlsx spreadsheet (readable by Microsoft Excel, Google Sheets, WPS)
     * without requiring bulky third-party POI libraries.
     */
    fun exportFinancialExcelXlsx(
        context: Context,
        project: ProjectEntity?,
        transactions: List<TransactionEntity>,
        calculations: List<CalculationEntity>
    ): Uri {
        val outFile = File(exportsDir(context), "SipilNusa_Laporan_Keuangan_${System.currentTimeMillis()}.xlsx")

        val totalIncome = transactions.filter { it.txType == "INCOME" }.sumOf { it.amountIdr }
        val totalExpense = transactions.filter { it.txType == "EXPENSE" }.sumOf { it.amountIdr }
        val totalRab = (project?.budgetPlanIdr ?: 0.0).takeIf { it > 0 } ?: calculations.sumOf { it.estimatedCostIdr }

        val sheet1Rows = mutableListOf<List<Any>>(
            listOf("LAPORAN KEUANGAN & RAB OTOMATIS - SIPILNUSA"),
            listOf("Proyek", project?.name ?: "Semua Proyek"),
            listOf("Lokasi", project?.location ?: "-"),
            listOf("Tanggal Ekspor", Formatters.formatDateTime(System.currentTimeMillis())),
            listOf(""),
            listOf("Keterangan", "Nilai (IDR)"),
            listOf("Total Rencana Anggaran Biaya (RAB)", totalRab),
            listOf("Total Pemasukan / Termin", totalIncome),
            listOf("Total Pengeluaran Aktual", totalExpense),
            listOf("Sisa Anggaran (RAB - Pengeluaran)", totalRab - totalExpense),
            listOf(""),
            listOf("NO", "TANGGAL", "URAIAN TRANSAKSI", "TIPE", "KATEGORI", "JUMLAH (IDR)", "CATATAN")
        )

        transactions.forEachIndexed { idx, tx ->
            sheet1Rows.add(
                listOf(
                    idx + 1,
                    Formatters.formatDate(tx.dateEpochMs),
                    tx.title,
                    tx.txType,
                    tx.category,
                    tx.amountIdr,
                    tx.notes.orEmpty()
                )
            )
        }

        if (calculations.isNotEmpty()) {
            sheet1Rows.add(listOf(""))
            sheet1Rows.add(listOf("RINCIAN RAB OTOMATIS DARI KALKULASI STRUKTUR SNI"))
            sheet1Rows.add(listOf("NO", "ELEMEN", "STANDAR SNI", "STATUS", "RASIO", "ESTIMASI BIAYA (IDR)"))
            calculations.forEachIndexed { idx, c ->
                sheet1Rows.add(
                    listOf(idx + 1, c.title, c.sniCode, c.status, c.safetyRatio, c.estimatedCostIdr)
                )
            }
        }

        val contentTypesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""

        val rootRelsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

        val workbookXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="Laporan Keuangan RAB" sheetId="1" r:id="rId1"/>
  </sheets>
</workbook>"""

        val workbookRelsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>"""

        val sheetXml = buildWorksheetXml(sheet1Rows)

        ZipOutputStream(FileOutputStream(outFile)).use { zip ->
            fun addEntry(name: String, content: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            addEntry("[Content_Types].xml", contentTypesXml)
            addEntry("_rels/.rels", rootRelsXml)
            addEntry("xl/workbook.xml", workbookXml)
            addEntry("xl/_rels/workbook.xml.rels", workbookRelsXml)
            addEntry("xl/worksheets/sheet1.xml", sheetXml)
        }

        return toFileUri(context, outFile)
    }

    fun exportFullDesignRabPdf(
        context: Context,
        design: FullBuildingDesignResult
    ): Uri {
        val doc = PdfDocument()
        val pageInfo1 = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page1 = doc.startPage(pageInfo1)
        val c1 = page1.canvas

        val headerPaint = Paint().apply { color = Color.parseColor("#134074") }
        c1.drawRect(0f, 0f, 595f, 88f, headerPaint)
        val titlePaint = Paint().apply {
            color = Color.WHITE; textSize = 17f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true
        }
        val subPaint = Paint().apply { color = Color.parseColor("#D6E4FF"); textSize = 10.5f; isAntiAlias = true }
        c1.drawText("DESAIN STRUKTUR SNI & RAB LENGKAP — SIPILNUSA", 34f, 38f, titlePaint)
        c1.drawText("${design.input.projectName} (${design.input.location}) | ${Formatters.formatDate(System.currentTimeMillis())}", 34f, 62f, subPaint)

        val bold = Paint().apply { color = Color.parseColor("#0F172A"); textSize = 11.5f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val text = Paint().apply { color = Color.parseColor("#334155"); textSize = 10f; isAntiAlias = true }
        val linePaint = Paint().apply { color = Color.parseColor("#CBD5E1"); strokeWidth = 1f }

        var y = 116f
        val arch = design.architecturalCompliance
        c1.drawText("1. RINGKASAN REGULASI SIPIL & ARSITEKTUR (SNI & PP 16/2021)", 34f, y, bold); y += 17f
        c1.drawText("• Lahan: ${design.landAreaSqm.toInt()} m² | Tapak: ${Formatters.formatDecimal(design.footprintWidthM, 1)}m × ${Formatters.formatDecimal(design.footprintDepthM, 1)}m (${design.footprintSqm.toInt()} m²)", 38f, y, text); y += 14f
        c1.drawText("• Luas Total (${design.input.floors} Lt): ${design.totalBuildingAreaSqm.toInt()} m² | Gempa: ${design.input.seismicZone} | GSB ±${Formatters.formatDecimal(arch.gsbFrontM, 1)}m | KDH ${Formatters.formatDecimal(arch.kdhPercent, 1)}%", 38f, y, text); y += 14f
        c1.drawText("• Arsitektur SNI: Ventilasi ${Formatters.formatDecimal(arch.providedOpeningSqm, 1)}m² (${arch.airChangesPerHour} ACH), WWR ${arch.windowToWallRatioPercent.toInt()}%, OTTV ${Formatters.formatDecimal(arch.ottvWattPerSqm, 1)} W/m² [${arch.overallArchitectureStatus}]", 38f, y, text); y += 14f
        c1.drawText("• ${design.pbgRegulationNote}", 38f, y, text); y += 20f

        c1.drawLine(34f, y, 561f, y, linePaint); y += 18f
        c1.drawText("2. HASIL DESAIN ELEMEN STRUKTUR SNI (STATUS: ${design.overallSniStatus})", 34f, y, bold); y += 18f
        design.structuralElements.forEach { el ->
            c1.drawText("${el.elementTitle}: ${el.dimensionOrProfile} [${el.status} ${(el.safetyRatio * 100).toInt()}%]", 38f, y, bold); y += 14f
            c1.drawText("   ${el.reinforcementOrConnection} (${el.sniCode})", 38f, y, text); y += 16f
        }

        y += 6f
        c1.drawLine(34f, y, 561f, y, linePaint); y += 18f
        c1.drawText("3. REKAPITULASI RENCANA ANGGARAN BIAYA (PERMEN PUPR 8/2023)", 34f, y, bold); y += 18f
        c1.drawText("• Biaya Langsung Konstruksi (Div. I–VII): ${Formatters.formatIdr(design.directCostIdr)}", 38f, y, text); y += 15f
        c1.drawText("• Overhead & Profit Kontraktor (10%): ${Formatters.formatIdr(design.overheadProfit10Idr)}", 38f, y, text); y += 15f
        c1.drawText("• PPN 11%: ${Formatters.formatIdr(design.ppn11Idr)}", 38f, y, text); y += 16f
        c1.drawText("• GRAND TOTAL RAB: ${Formatters.formatIdr(design.grandTotalIdr)} (${Formatters.formatIdr(design.costPerSqmIdr)} / m²)", 38f, y, bold); y += 22f

        doc.finishPage(page1)

        // Page 2+: Rincian Item Pekerjaan RAB (Multi-page pagination so no item is truncated)
        var pageNum = 2
        var curPage = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
        var c = curPage.canvas
        var yItem = 48f
        c.drawText("4. RINCIAN ITEM PEKERJAAN RAB (AHSP PERMEN PUPR 8/2023)", 34f, yItem, bold)
        yItem += 20f

        design.rabItems.forEachIndexed { idx, item ->
            if (yItem > 792f) {
                doc.finishPage(curPage)
                pageNum++
                curPage = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
                c = curPage.canvas
                yItem = 48f
                c.drawText("4. RINCIAN ITEM PEKERJAAN RAB (LANJUTAN — HAL. $pageNum)", 34f, yItem, bold)
                yItem += 20f
            }
            c.drawText("${idx + 1}. [Div.${item.divisionCode}] ${item.itemName.take(42)} (${Formatters.formatDecimal(item.volume, 1)} ${item.unit})", 36f, yItem, text)
            c.drawText(Formatters.formatIdr(item.totalPriceIdr), 440f, yItem, text)
            yItem += 15f
        }

        doc.finishPage(curPage)
        val outFile = File(exportsDir(context), "SipilNusa_Desain_RAB_${System.currentTimeMillis()}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return toFileUri(context, outFile)
    }

    fun exportBitmapPng(
        context: Context,
        bitmap: android.graphics.Bitmap,
        prefix: String = "SipilNusa_Render_4K"
    ): Uri {
        val outFile = File(exportsDir(context), "${prefix}_${System.currentTimeMillis()}.png")
        FileOutputStream(outFile).use { fos ->
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, fos)
        }
        return toFileUri(context, outFile)
    }

    fun saveBitmapToGallery(
        context: Context,
        bitmap: android.graphics.Bitmap,
        fileNamePrefix: String = "SipilNusa_D5_Lumion_4K"
    ): Uri? {
        val displayName = "${fileNamePrefix}_${System.currentTimeMillis()}.png"
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/SipilNusa")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        return try {
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
            } ?: return null
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        } catch (_: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            null
        }
    }

    fun exportFullDesignRabExcelXlsx(
        context: Context,
        design: FullBuildingDesignResult
    ): Uri {
        val outFile = File(exportsDir(context), "SipilNusa_RAB_Lengkap_${System.currentTimeMillis()}.xlsx")
        val archXls = design.architecturalCompliance
        val rows = mutableListOf<List<Any>>(
            listOf("DESAIN BANGUNAN DARI AWAL BERDASARKAN SNI SIPIL & ARSITEKTUR SERTA RAB LENGKAP"),
            listOf("Nama Proyek", design.input.projectName),
            listOf("Lokasi", design.input.location),
            listOf("Luas Lahan / Bangunan", "${design.landAreaSqm.toInt()} m2 / ${design.totalBuildingAreaSqm.toInt()} m2 (${design.input.floors} Lt)"),
            listOf("Sistem Struktur", design.input.structuralSystem.label),
            listOf("Kepatuhan PBG / PP 16/2021", design.pbgRegulationNote),
            listOf("Audit Arsitektur SNI (03-1733/6572/6575/1746)", "Status ${archXls.overallArchitectureStatus} | GSB ${Formatters.formatDecimal(archXls.gsbFrontM, 1)}m | KDH ${Formatters.formatDecimal(archXls.kdhPercent, 1)}% | Ventilasi ${Formatters.formatDecimal(archXls.providedOpeningSqm, 1)}m2 | WWR ${archXls.windowToWallRatioPercent.toInt()}% | OTTV ${Formatters.formatDecimal(archXls.ottvWattPerSqm, 1)} W/m2"),
            listOf(""),
            listOf("RINGKASAN STRUKTUR SNI"),
            listOf("ELEMEN", "DIMENSI / PROFIL", "TULANGAN / SAMBUNGAN", "STANDAR SNI", "STATUS", "RASIO")
        )
        design.structuralElements.forEach { el ->
            rows += listOf(el.elementTitle, el.dimensionOrProfile, el.reinforcementOrConnection, el.sniCode, el.status, el.safetyRatio)
        }
        rows += listOf("")
        rows += listOf("RINCIAN ANGGARAN BIAYA (RAB) AHSP PERMEN PUPR 8/2023")
        rows += listOf("DIV", "KATEGORI", "URAIAN PEKERJAAN", "VOLUME", "SATUAN", "HARGA SATUAN (IDR)", "TOTAL HARGA (IDR)", "ACUAN")
        design.rabItems.forEach { item ->
            rows += listOf(item.divisionCode, item.divisionName, item.itemName, item.volume, item.unit, item.unitPriceIdr, item.totalPriceIdr, item.sniNote)
        }
        rows += listOf("")
        rows += listOf("", "", "Biaya Langsung Konstruksi", "", "", "", design.directCostIdr)
        rows += listOf("", "", "Overhead & Profit (10%)", "", "", "", design.overheadProfit10Idr)
        rows += listOf("", "", "PPN (11%)", "", "", "", design.ppn11Idr)
        rows += listOf("", "", "GRAND TOTAL RAB", "", "", "", design.grandTotalIdr)
        rows += listOf("", "", "Estimasi Biaya per m2", "", "", "", design.costPerSqmIdr)

        val contentTypesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-officedocument.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""

        val rootRelsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

        val workbookXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="Desain SNI dan RAB" sheetId="1" r:id="rId1"/>
  </sheets>
</workbook>"""

        val workbookRelsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>"""

        val sheetXml = buildWorksheetXml(rows)
        ZipOutputStream(FileOutputStream(outFile)).use { zip ->
            fun addEntry(name: String, content: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            addEntry("[Content_Types].xml", contentTypesXml)
            addEntry("_rels/.rels", rootRelsXml)
            addEntry("xl/workbook.xml", workbookXml)
            addEntry("xl/_rels/workbook.xml.rels", workbookRelsXml)
            addEntry("xl/worksheets/sheet1.xml", sheetXml)
        }
        return toFileUri(context, outFile)
    }

    private fun buildWorksheetXml(rows: List<List<Any>>): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
        rows.forEachIndexed { rIdx, row ->
            val rowNum = rIdx + 1
            sb.append("""<row r="$rowNum">""")
            row.forEachIndexed { cIdx, cellVal ->
                val colRef = "${colLetter(cIdx)}$rowNum"
                when (cellVal) {
                    is Number -> sb.append("""<c r="$colRef"><v>${cellVal}</v></c>""")
                    else -> {
                        val escaped = escapeXml(cellVal.toString())
                        sb.append("""<c r="$colRef" t="inlineStr"><is><t>$escaped</t></is></c>""")
                    }
                }
            }
            sb.append("</row>")
        }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private fun colLetter(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.append(('A'.code + (n % 26)).toChar())
            n = (n / 26) - 1
        }
        return sb.reverse().toString()
    }

    private fun escapeXml(input: String): String =
        input.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
}
