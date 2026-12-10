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

enum class TripType(val key: String, val label: String, val emoji: String) {
    UNICO("unico", "País único", "📍"),
    MULTIPLOS("multiplos", "Vários países", "🗺️"),
    MOCHILAO("mochilao", "Mochilão", "🎒"),
    ROADTRIP("roadtrip", "Road trip", "🚗"),
    CRUZEIRO("cruzeiro", "Cruzeiro", "🚢"),
    TRABALHO("trabalho", "Trabalho", "💼"),
    BATEVOLTA("batevolta", "Bate e volta", "⚡"),
    ;

    companion object {
        fun of(key: String): TripType = entries.firstOrNull { it.key == key } ?: UNICO
    }
}

/** Fase escolhida pela pessoa. "Em viagem" e "Concluída" saem das datas. */
enum class TripStage(val key: String, val label: String) {
    IDEIA("ideia", "Ideia"),
    PLANEJANDO("planejando", "Planejando"),
    MARCADA("marcada", "Marcada"),
    ;

    companion object {
        fun of(key: String): TripStage = entries.firstOrNull { it.key == key } ?: PLANEJANDO
    }
}
