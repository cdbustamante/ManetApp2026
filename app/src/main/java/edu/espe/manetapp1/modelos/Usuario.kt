package edu.espe.manetapp1.modelos

data class Usuario(
    val idLogico: String
) {

    val nombre: String
        get() {
            val partes = idLogico.split("_")
            return if (partes.size >= 2) {
                partes[1] // Retorna la parte del medio (Nombre)
            } else {
                idLogico // Si falla el formato, muestra todo el ID
            }
        }

    val cluster: String
        get() {
            val partes = idLogico.split("_")
            return if (partes.isNotEmpty()) {
                partes[0] // Retorna la primera parte (Cluster)
            } else {
                "?"
            }
        }

    val token: String
        get() {
            val partes = idLogico.split("_")
            return if (partes.size >= 3) {
                partes[2] // Retorna la tercera parte
            } else {
                ""
            }
        }
}