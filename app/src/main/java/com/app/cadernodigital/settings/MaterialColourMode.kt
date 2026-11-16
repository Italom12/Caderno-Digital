package com.app.cadernodigital.settings

enum class MaterialColourMode(val id: String) {
    /** NEUTRAL: o padrão do Caderno Digital, preto e branco (fundo branco no claro, preto no escuro). */
    NEUTRAL("neutral"), SYSTEM("system"), SINGLE("single"), DUAL("dual");

    companion object {
        fun fromId(id: String): MaterialColourMode? = entries.firstOrNull { it.id == id }
    }
}
