package app.delta.data.db

enum class Category(val key: String, val label: String, val emoji: String) {
    INBOX("inbox", "A classificar", "📥"),
    PONTO("ponto", "Ponto turístico", "🏛️"),
    TRILHA("trilha", "Trilha", "🥾"),
    NATUREZA("natureza", "Natureza", "🌲"),
    PRAIA("praia", "Praia", "🏖️"),
    MUSEU("museu", "Museu", "🖼️"),
    RESTAURANTE("restaurante", "Restaurante", "🍝"),
    BAR("bar", "Bar e vida noturna", "🍸"),
    EVENTO("evento", "Evento", "🎉"),
    HOSPEDAGEM("hospedagem", "Hospedagem", "🏨"),
    EXPERIENCIA("experiencia", "Experiência", "✨"),
    COMPRAS("compras", "Compras", "🛍️"),
    TRANSPORTE("transporte", "Transporte", "🚆"),
    DICA("dica", "Dica", "💡");

    companion object {
        fun of(key: String): Category = entries.firstOrNull { it.key == key } ?: INBOX
    }
}

enum class ItemStatus(val key: String, val label: String) {
    QUERO("quero", "Quero ir"),
    TALVEZ("talvez", "Talvez"),
    AGENDADO("agendado", "Agendado"),
    VISITADO("visitado", "Visitado"),
    DESCARTADO("descartado", "Descartado");

    companion object {
        fun of(key: String): ItemStatus = entries.firstOrNull { it.key == key } ?: QUERO
    }
}

enum class CountryStatus(val key: String, val label: String) {
    SONHO("sonho", "Sonho"),
    PLANEJANDO("planejando", "Planejando"),
    MARCADA("marcada", "Viagem marcada"),
    VISITADO("visitado", "Visitado");

    companion object {
        fun of(key: String): CountryStatus = entries.firstOrNull { it.key == key } ?: SONHO
    }
}

val researchTopics = listOf("Roteiro", "Transporte", "Dinheiro", "Documentos", "Saúde", "Comida", "Dicas")
