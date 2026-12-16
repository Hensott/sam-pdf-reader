package com.kir3e.pdfreader.domain.model

enum class ReadingMode {
    PAGED,
    VERTICAL_SCROLL;

    companion object {
        fun fromStorage(value: String?): ReadingMode =
            entries.firstOrNull { it.name == value } ?: PAGED
    }
}
