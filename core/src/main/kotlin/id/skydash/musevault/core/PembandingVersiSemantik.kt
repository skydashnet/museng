package id.skydash.musevault.core

object PembandingVersiSemantik {
    data class VersiSemantik(
        val mayor: Int,
        val minor: Int,
        val tambalan: Int,
        val prarilis: String? = null,
    ) : Comparable<VersiSemantik> {
        override fun compareTo(other: VersiSemantik): Int {
            if (mayor != other.mayor) return mayor.compareTo(other.mayor)
            if (minor != other.minor) return minor.compareTo(other.minor)
            if (tambalan != other.tambalan) return tambalan.compareTo(other.tambalan)
            if (prarilis == other.prarilis) return 0
            if (prarilis == null) return 1
            if (other.prarilis == null) return -1
            return prarilis.compareTo(other.prarilis)
        }
    }

    fun urai(teksVersi: String): VersiSemantik? {
        val bersih = teksVersi.trim().removePrefix("v").removePrefix("V")
        if (bersih.isEmpty()) return null
        val bagianPra = bersih.split("-", limit = 2)
        val angka = bagianPra[0].split(".")
        if (angka.isEmpty() || angka.size > 3) return null
        val mayor = angka.getOrNull(0)?.toIntOrNull() ?: return null
        val minor = angka.getOrNull(1)?.toIntOrNull() ?: 0
        val tambalan = angka.getOrNull(2)?.toIntOrNull() ?: 0
        val pra = bagianPra.getOrNull(1)?.takeIf { it.isNotBlank() }
        return VersiSemantik(mayor, minor, tambalan, pra)
    }

    fun apakahLebihBaru(versiKandidat: String, versiSaatIni: String): Boolean {
        val kandidat = urai(versiKandidat) ?: return false
        val saatIni = urai(versiSaatIni) ?: return false
        return kandidat > saatIni
    }
}
