package com.example.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.model.TransactionItem
import java.io.File

object CsvExportHelper {
    fun exportTransactionsCsv(
        context: Context,
        transactions: List<TransactionItem>,
        primaryCurrency: String
    ): Result<Intent> {
        return try {
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(dir, "metaclara_movimientos.csv")
            val csvContent = buildCsvContent(transactions, primaryCurrency)
            file.writeText(csvContent, Charsets.UTF_8)

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Historial MetaClara ($primaryCurrency)")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            Result.success(Intent.createChooser(shareIntent, "Exportar historial CSV"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun buildCsvContent(
        transactions: List<TransactionItem>,
        primaryCurrency: String
    ): String {
        val sb = StringBuilder()
        // UTF-8 BOM for clean Excel / Google Sheets Spanish accent rendering
        sb.append("\uFEFF")
        sb.append("Fecha,Hora,Tipo,Titulo,Categoria,Moneda,Monto_${primaryCurrency},Monto_Bs,Tasa_Aplicada,Monto_Original,Gasto_Hormiga,Origen,Referencia\n")
        transactions.forEach { tx ->
            val monedaLabel = ExactCurrencyMath.normalizeCurrencyLabel(tx.originalCurrency)
            sb.append(
                listOf(
                    escapeCsv(tx.dateIso),
                    "${tx.hourOfDay}:00",
                    escapeCsv(tx.kindEnum.labelEs),
                    escapeCsv(tx.title),
                    escapeCsv(tx.category),
                    escapeCsv(monedaLabel),
                    String.format(java.util.Locale.US, "%.2f", tx.frozenUsd),
                    String.format(java.util.Locale.US, "%.2f", tx.frozenBs),
                    String.format(java.util.Locale.US, "%.4f", tx.frozenRate),
                    String.format(java.util.Locale.US, "%.2f", tx.originalAmount),
                    if (tx.antExpense) "Si" else "No",
                    escapeCsv(tx.sourceEnum.labelEs),
                    escapeCsv(tx.merchantRef.orEmpty())
                ).joinToString(",")
            )
            sb.append("\n")
        }
        return sb.toString()
    }

    private fun escapeCsv(value: String): String {
        val cleaned = value.replace("\"", "\"\"")
        return "\"$cleaned\""
    }
}
