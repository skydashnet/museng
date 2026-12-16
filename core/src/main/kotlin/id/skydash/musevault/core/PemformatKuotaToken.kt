package id.skydash.musevault.core

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

data class RingkasanTokenEkstra(
    val totalTeks: String,
    val sisaTeks: String,
    val persenTerpakai: Int?,
)

object PemformatKuotaToken {
    private val POLA_SISA_TOKEN = Regex(
        """(?:sisa|left|remaining)\s*:?\s*([0-9]+(?:[.,][0-9]+)?)\s*(Rb|Jt|[KMB])?\s*(?:tokens?)?|([0-9]+(?:[.,][0-9]+)?)\s*(Rb|Jt|[KMB])?\s*(?:tokens?\s*(?:left|remaining)|sisa)""",
        RegexOption.IGNORE_CASE,
    )
    private val POLA_UNIT_SINGKAT = Regex(
        """([0-9]+(?:[.,][0-9]+)?)\s*(Rb|Jt|[KMB])\b""",
        RegexOption.IGNORE_CASE,
    )
    private val POLA_ANGKA_SAJA = Regex("""^([0-9]+(?:[.,][0-9]+)?)$""")

    fun ringkasanTokenEkstra(
        totalTokenEkstra: String,
        sisaTokenEkstra: String,
        infoKuotaEkstra: String,
        persenKuotaEkstra: Int?,
    ): RingkasanTokenEkstra? {
        val persenAman = persenKuotaEkstra?.coerceIn(0, 100)
        val totalBersih = totalTokenEkstra.trim()
        val sisaBersih = sisaTokenEkstra.trim()

        val sisaUiAngka = ekstrakJumlahToken(infoKuotaEkstra)
        val totalRawAngka = ekstrakNilaiToken(totalBersih)
        val sisaRawAngka = ekstrakNilaiToken(sisaBersih)

        val pakaiSisaUi = sisaUiAngka != null && (
            sisaRawAngka == null || !apakahSkalaKonsisten(sisaUiAngka, sisaRawAngka)
            )

        val sisaFinal = when {
            pakaiSisaUi -> formatAngkaRingkas(sisaUiAngka!!)
            sisaRawAngka != null -> formatAngkaRingkas(sisaRawAngka)
            sisaBersih.isNotEmpty() -> sisaBersih
            sisaUiAngka != null -> formatAngkaRingkas(sisaUiAngka)
            else -> ""
        }

        val totalFinal = when {
            pakaiSisaUi -> hitungTotalDariSisa(
                sisa = sisaUiAngka!!,
                persenTerpakai = persenAman,
                totalRaw = totalRawAngka,
                sisaRaw = sisaRawAngka,
            )
            totalRawAngka != null -> formatAngkaRingkas(totalRawAngka)
            totalBersih.isNotEmpty() -> totalBersih
            sisaUiAngka != null -> hitungTotalDariSisa(
                sisa = sisaUiAngka,
                persenTerpakai = persenAman,
                totalRaw = null,
                sisaRaw = null,
            )
            else -> ""
        }

        if (totalFinal.isEmpty() && sisaFinal.isEmpty() && infoKuotaEkstra.isBlank() && persenAman == null) {
            return null
        }

        return RingkasanTokenEkstra(
            totalTeks = totalFinal,
            sisaTeks = sisaFinal,
            persenTerpakai = persenAman,
        )
    }

    fun formatTeksIndonesia(teks: String): String {
        if (teks.isBlank()) return teks
        return POLA_UNIT_SINGKAT.replace(teks) { hasil ->
            val dasar = hasil.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return@replace hasil.value
            val nilai = dasar * faktorUnit(hasil.groupValues[2])
            formatAngkaRingkas(nilai)
        }
    }

    private fun apakahSkalaKonsisten(nilaiA: Double, nilaiB: Double): Boolean {
        if (nilaiA == 0.0 && nilaiB == 0.0) return true
        if (nilaiA <= 0.0 || nilaiB <= 0.0) return false
        val rasio = nilaiA / nilaiB
        return rasio in 0.75..1.35
    }

    private fun hitungTotalDariSisa(
        sisa: Double,
        persenTerpakai: Int?,
        totalRaw: Double?,
        sisaRaw: Double?,
    ): String = when {
        persenTerpakai == 0 -> formatAngkaRingkas(sisa)
        persenTerpakai != null && persenTerpakai in 1..99 -> {
            val estimasi = sisa / ((100.0 - persenTerpakai) / 100.0)
            formatAngkaRingkas(estimasi)
        }
        totalRaw != null && sisaRaw != null && sisaRaw > 0.0 -> {
            formatAngkaRingkas(sisa * (totalRaw / sisaRaw))
        }
        else -> ""
    }

    private fun ekstrakNilaiToken(teks: String): Double? {
        if (teks.isBlank()) return null
        ekstrakJumlahToken(teks)?.let { return it }
        val mAngka = POLA_ANGKA_SAJA.find(teks.trim()) ?: return null
        return mAngka.groupValues[1].replace(',', '.').toDoubleOrNull()
    }

    internal fun ekstrakJumlahToken(teks: String): Double? {
        if (teks.isBlank()) return null
        val mSisa = POLA_SISA_TOKEN.find(teks)
        if (mSisa != null) {
            val angkaTeks = (mSisa.groupValues[1].ifBlank { mSisa.groupValues[3] }).replace(',', '.')
            val unitTeks = mSisa.groupValues[2].ifBlank { mSisa.groupValues[4] }
            val dasar = angkaTeks.toDoubleOrNull()
            if (dasar != null) return dasar * faktorUnit(unitTeks)
        }
        val mUnit = POLA_UNIT_SINGKAT.find(teks) ?: return null
        val dasar = mUnit.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
        return dasar * faktorUnit(mUnit.groupValues[2])
    }

    internal fun formatAngkaRingkas(nilai: Double): String {
        if (!nilai.isFinite() || nilai < 0.0) return "0"
        return when {
            nilai >= 1_000_000_000.0 -> formatDenganSatuan(nilai / 1_000_000_000.0, "B")
            nilai >= 1_000_000.0 -> formatDenganSatuan(nilai / 1_000_000.0, "Jt")
            nilai >= 1_000.0 -> formatDenganSatuan(nilai / 1_000.0, "Rb")
            else -> nilai.roundToLong().toString()
        }
    }

    private fun formatDenganSatuan(angka: Double, satuan: String): String {
        val bulat = angka.roundToLong().toDouble()
        val nilaiTeks = if (abs(angka - bulat) < 0.05) {
            bulat.toLong().toString()
        } else {
            String.format(Locale.US, "%.1f", angka).trimEnd('0').trimEnd('.')
        }
        return "$nilaiTeks $satuan"
    }

    private fun faktorUnit(unit: String): Double = when (unit.uppercase(Locale.US)) {
        "B" -> 1_000_000_000.0
        "M", "JT" -> 1_000_000.0
        "K", "RB" -> 1_000.0
        else -> 1.0
    }
}
