package com.example.data

import androidx.compose.runtime.Immutable

@Immutable
data class OfficialPyqSource(
    val id: String,
    val title: String,
    val subtitle: String,
    val url: String,
    val badge: String,
)

/**
 * Verified official NTA / NIC / NCERT free public resources where NEET-UG aspirants
 * can legally view or download past question papers, official mock tests, and Exemplar PDFs.
 */
object PyqSourceCatalog {

    val yearOptions: List<String> = listOf(
        "All 2018–2025",
        "2025",
        "2024",
        "2023",
        "2022",
        "2021",
        "2020",
        "2019",
        "2018",
        "2017",
        "2016",
        "2015",
    )

    val officialSources: List<OfficialPyqSource> = listOf(
        OfficialPyqSource(
            id = "nta_neet_nic",
            title = "NTA NEET-UG Official Portal",
            subtitle = "Official syllabus, notices & public NEET-UG updates (neet.nta.nic.in)",
            url = "https://neet.nta.nic.in/",
            badge = "OFFICIAL NIC",
        ),
        OfficialPyqSource(
            id = "nta_downloads",
            title = "NTA Past Question Papers",
            subtitle = "Free official downloadable previous-year PDF papers (nta.ac.in/Downloads)",
            url = "https://www.nta.ac.in/Downloads",
            badge = "FREE PDF",
        ),
        OfficialPyqSource(
            id = "nta_abhyas",
            title = "NTA Abhyas Mock Papers",
            subtitle = "Official chapter-wise & full-syllabus practice tests (nta.ac.in/abhyas)",
            url = "https://www.nta.ac.in/abhyas",
            badge = "NTA MOCK",
        ),
        OfficialPyqSource(
            id = "nta_quiz",
            title = "NTA Student Practice Quiz",
            subtitle = "Free official computer-based exam practice portal (nta.ac.in/Quiz)",
            url = "https://www.nta.ac.in/Quiz",
            badge = "ONLINE QUIZ",
        ),
        OfficialPyqSource(
            id = "ncert_exemplar_en",
            title = "NCERT Exemplar (English PDF)",
            subtitle = "High-yield Class 11 & 12 PCB MCQs & Assertion-Reason (ncert.nic.in)",
            url = "https://ncert.nic.in/exemplar-problems.php?ln=en",
            badge = "NCERT EN",
        ),
        OfficialPyqSource(
            id = "ncert_exemplar_hi",
            title = "NCERT Exemplar (Hindi PDF)",
            subtitle = "कक्षा 11 व 12 भौतिकी, रसायन, जीव विज्ञान प्रश्न बैंक (ncert.nic.in)",
            url = "https://ncert.nic.in/exemplar-problems.php?ln=hi",
            badge = "NCERT HI",
        ),
    )
}
