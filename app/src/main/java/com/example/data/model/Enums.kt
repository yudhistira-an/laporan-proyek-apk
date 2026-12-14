package com.example.data.model

enum class ProjectStatus(val label: String) {
    AKTIF("Aktif"),
    SELESAI("Selesai"),
    TERTUNDA("Tertunda");

    companion object {
        fun fromString(raw: String?): ProjectStatus =
            entries.firstOrNull { it.name == raw } ?: AKTIF
    }
}

enum class ReportPeriodType(val label: String, val badge: String) {
    HARIAN("Harian", "HAR"),
    MINGGUAN("Mingguan", "MGG"),
    BULANAN("Bulanan", "BLN");

    companion object {
        fun fromString(raw: String?): ReportPeriodType =
            entries.firstOrNull { it.name == raw } ?: HARIAN
    }
}

enum class FieldCondition(val label: String) {
    CERAH("Cerah"),
    BERAWAN("Berawan"),
    HUJAN("Hujan"),
    NORMAL("Normal"),
    DARURAT("Kendala / Darurat");

    companion object {
        fun fromString(raw: String?): FieldCondition =
            entries.firstOrNull { it.name == raw } ?: NORMAL
    }
}

enum class ReportStatus(val label: String) {
    DRAFT("Draf"),
    FINAL("Final");

    companion object {
        fun fromString(raw: String?): ReportStatus =
            entries.firstOrNull { it.name == raw } ?: FINAL
    }
}
