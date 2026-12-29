package com.smartcard.ai.export

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.smartcard.ai.data.model.CardEntity
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ExportManager(private val context: Context) {

    fun exportToCsv(cards: List<CardEntity>): File {
        val exportDir = File(context.cacheDir, "exports")
        if (!exportDir.exists()) exportDir.mkdirs()

        val csvFile = File.createTempFile("SmartCards_", ".csv", exportDir)

        FileWriter(csvFile).use { writer ->
            // Header line
            writer.append("ID,Type,Name,Company,Designation,Phone,WhatsApp,Email,Website,Address,Category,Tags,Notes,Date Added,FollowUp Date\n")

            // Data rows
            for (card in cards) {
                val followUpText = card.followUpDate?.let {
                    SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(it))
                } ?: ""
                val addedText = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(card.dateAdded))

                val row = listOf(
                    card.id.toString(),
                    card.type.displayName,
                    escapeCsv(card.name),
                    escapeCsv(card.company),
                    escapeCsv(card.designation),
                    escapeCsv(card.phone),
                    escapeCsv(card.whatsapp),
                    escapeCsv(card.email),
                    escapeCsv(card.website),
                    escapeCsv(card.address),
                    card.category.displayName,
                    escapeCsv(card.tags.joinToString(";")),
                    escapeCsv(card.notes),
                    addedText,
                    followUpText
                )
                writer.append(row.joinToString(",") + "\n")
            }
        }
        return csvFile
    }

    fun exportToVCard(cards: List<CardEntity>): File {
        val exportDir = File(context.cacheDir, "exports")
        if (!exportDir.exists()) exportDir.mkdirs()

        val vcfFile = File.createTempFile("SmartCards_", ".vcf", exportDir)

        FileWriter(vcfFile).use { writer ->
            for (card in cards) {
                writer.append("BEGIN:VCARD\n")
                writer.append("VERSION:3.0\n")
                writer.append("FN:${vCardText(card.name)}\n")
                if (card.company.isNotEmpty()) writer.append("ORG:${vCardText(card.company)}\n")
                if (card.designation.isNotEmpty()) writer.append("TITLE:${vCardText(card.designation)}\n")
                if (card.phone.isNotEmpty()) writer.append("TEL;TYPE=CELL:${vCardText(card.phone)}\n")
                if (card.email.isNotEmpty()) writer.append("EMAIL;TYPE=INTERNET:${vCardText(card.email)}\n")
                if (card.website.isNotEmpty()) writer.append("URL:${vCardText(card.website)}\n")
                if (card.address.isNotEmpty()) writer.append("ADR;TYPE=WORK:;;${vCardText(card.address)}\n")
                if (card.notes.isNotEmpty()) writer.append("NOTE:${vCardText(card.notes)}\n")
                writer.append("END:VCARD\n\n")
            }
        }
        return vcfFile
    }

    fun shareFile(file: File, mimeType: String, title: String) {
        val contentUri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            clipData = android.content.ClipData.newRawUri("SmartCard", contentUri)
            putExtra(Intent.EXTRA_STREAM, contentUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooserIntent = Intent.createChooser(shareIntent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooserIntent)
    }

    suspend fun share(cards: List<CardEntity>, csv: Boolean) {
        try {
            val file = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                if (csv) exportToCsv(cards) else exportToVCard(cards)
            }
            shareFile(file, if (csv) "text/csv" else "text/vcard", "Share selected cards")
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            android.widget.Toast.makeText(context, "Could not share cards. Check storage and available apps.", android.widget.Toast.LENGTH_LONG).show()
        }
    }
}
