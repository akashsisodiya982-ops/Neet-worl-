package com.example.data

import androidx.compose.runtime.Immutable

/**
 * Structured, verified NCERT Knowledge Entry used for Retrieval-Augmented Generation (RAG).
 *
 * Honesty & Copyright Guarantee:
 * - Full copyrighted NCERT textbook PDFs are NOT bundled verbatim inside the APK.
 * - Every entry links directly to the official free NCERT PDF source on ncert.nic.in
 *   (and never invents fake page numbers or verbatim quotes).
 */
@Immutable
data class NcertKnowledgeEntry(
    val id: String,
    val subject: NeetSubject,
    val classLevel: Int,
    val chapter: String,
    val topic: String,
    val subtopic: String,
    val keyFactOrFormula: String,
    val definition: String,
    val trapWarning: String,
    val verifiedQa: String,
    val officialSourceUrl: String,
    val keywords: Set<String>,
)

enum class AiTaskKind(val apiCode: String, val label: String) {
    FAST("FAST", "Fast Concept"),
    PHYSICS_NUMERICAL("PHYSICS_NUMERICAL", "Physics Numerical"),
    CHEMISTRY_REACTION("CHEMISTRY_REACTION", "Chemistry Reaction"),
    BIOLOGY_NCERT("BIOLOGY_NCERT", "Biology / NCERT"),
    VISION("VISION", "Photo / Diagram Vision"),
    GENERAL("GENERAL", "General NEET"),
}

/**
 * Lightweight on-device NCERT RAG Index + Task Classifier + Answer Verification Rules.
 * Token-efficient: injects only the top 2–4 matching verified entries into AI prompts.
 */
object NcertKnowledgeEngine {

    private val verifiedDefinitionsAndQa: List<NcertKnowledgeEntry> by lazy {
        listOf(
            NcertKnowledgeEntry(
                id = "rag_bio_cell_mito",
                subject = NeetSubject.BIOLOGY,
                classLevel = 11,
                chapter = "Cell: The Unit of Life",
                topic = "Semi-autonomous Organelles",
                subtopic = "Mitochondria & Chloroplasts",
                keyFactOrFormula = "Both possess circular dsDNA, RNA molecules, and 70S ribosomes.",
                definition = "Semi-autonomous organelles divide by fission and synthesize some of their own proteins.",
                trapWarning = "NEET trap: Cytoplasmic ribosomes in eukaryotes are 80S, NOT 70S.",
                verifiedQa = "Q: Ribosome type inside mitochondria? A: 70S (same as prokaryotes).",
                officialSourceUrl = "https://ncert.nic.in/textbook/pdf/kebo108.pdf",
                keywords = setOf("mitochondria", "chloroplast", "ribosome", "70s", "80s", "dna", "cell", "organelle"),
            ),
            NcertKnowledgeEntry(
                id = "rag_bio_biomolecules_rubisco",
                subject = NeetSubject.BIOLOGY,
                classLevel = 11,
                chapter = "Biomolecules",
                topic = "Proteins",
                subtopic = "Most Abundant Proteins",
                keyFactOrFormula = "Collagen = most abundant in animal world; RuBisCO = most abundant in whole biosphere.",
                definition = "Enzymes are mostly proteinaceous catalysts (exception: ribozymes are catalytic RNAs).",
                trapWarning = "Do not confuse 'animal world' (Collagen) with 'whole biosphere' (RuBisCO).",
                verifiedQa = "Q: Most abundant protein in biosphere? A: RuBisCO (Ribulose bisphosphate carboxylase-oxygenase).",
                officialSourceUrl = "https://ncert.nic.in/textbook/pdf/kebo109.pdf",
                keywords = setOf("rubisco", "collagen", "protein", "biosphere", "enzyme", "ribozyme", "biomolecule"),
            ),
            NcertKnowledgeEntry(
                id = "rag_chem_goc_markov",
                subject = NeetSubject.CHEMISTRY,
                classLevel = 11,
                chapter = "Hydrocarbons",
                topic = "Alkene Additions",
                subtopic = "Markovnikov & Kharasch Peroxide Effect",
                keyFactOrFormula = "Anti-Markovnikov (peroxide effect) occurs ONLY with HBr, NOT HCl or HI.",
                definition = "Free-radical addition of HBr to unsymmetrical alkenes in presence of organic peroxide gives the anti-Markovnikov product.",
                trapWarning = "Classic trap: With HCl or HI + peroxide, addition still follows Markovnikov (ionic) rule.",
                verifiedQa = "Q: Why no peroxide effect with HCl/HI? A: H–Cl bond is too strong to cleave homolytically; I• radicals dimerize to I2.",
                officialSourceUrl = "https://ncert.nic.in/textbook/pdf/kech203.pdf",
                keywords = setOf("markovnikov", "peroxide", "kharasch", "hbr", "hcl", "hi", "alkene", "hydrocarbon", "radical"),
            ),
            NcertKnowledgeEntry(
                id = "rag_chem_periodicity_ege",
                subject = NeetSubject.CHEMISTRY,
                classLevel = 11,
                chapter = "Classification of Elements and Periodicity",
                topic = "Periodic Trends",
                subtopic = "Electron Gain Enthalpy",
                keyFactOrFormula = "More negative ΔegH: Cl > F > Br > I (and S > Se > Te > Po > O).",
                definition = "Electron gain enthalpy is the enthalpy change when an isolated gaseous atom accepts an electron.",
                trapWarning = "Small 2p orbitals of F and O create strong inter-electronic repulsion for incoming electrons.",
                verifiedQa = "Q: Which halogen has most negative electron gain enthalpy? A: Chlorine (Cl), NOT Fluorine (F).",
                officialSourceUrl = "https://ncert.nic.in/textbook/pdf/kech103.pdf",
                keywords = setOf("electron gain", "enthalpy", "chlorine", "fluorine", "halogen", "periodicity", "oxygen", "sulfur"),
            ),
            NcertKnowledgeEntry(
                id = "rag_phy_thermo_sign",
                subject = NeetSubject.PHYSICS,
                classLevel = 11,
                chapter = "Thermodynamics",
                topic = "First Law of Thermodynamics",
                subtopic = "Work Sign Convention",
                keyFactOrFormula = "Physics: ΔQ = ΔU + W (W > 0 when gas expands / done BY gas). Chemistry: ΔU = q + w (w > 0 when done ON gas).",
                definition = "Conservation of energy applied to heat transfer, internal energy change, and mechanical work.",
                trapWarning = "Always check whether the question is Physics (+W by gas) or Chemistry (+w on gas) before plugging numbers!",
                verifiedQa = "Q: For ideal gas isothermal process, ΔU = ? A: Zero (ΔU depends only on T for ideal gas).",
                officialSourceUrl = "https://ncert.nic.in/textbook/pdf/keph204.pdf",
                keywords = setOf("thermodynamics", "first law", "work", "isothermal", "adiabatic", "enthalpy", "delta u", "cp", "cv"),
            ),
            NcertKnowledgeEntry(
                id = "rag_phy_modern_photo",
                subject = NeetSubject.PHYSICS,
                classLevel = 12,
                chapter = "Dual Nature of Radiation and Matter",
                topic = "Photoelectric Effect",
                subtopic = "Einstein Equation & Stopping Potential",
                keyFactOrFormula = "K_max = hν − Φ₀ = eV₀ | Threshold: Φ₀ = hν₀ = hc/λ₀ | hc ≈ 1240 eV·nm",
                definition = "Stopping potential V₀ is the minimum negative collector potential that stops the fastest photoelectrons.",
                trapWarning = "Increasing light intensity increases photocurrent, NOT K_max or stopping potential V₀.",
                verifiedQa = "Q: What happens to V₀ if intensity doubles at fixed frequency? A: No change.",
                officialSourceUrl = "https://ncert.nic.in/textbook/pdf/leph203.pdf",
                keywords = setOf("photoelectric", "stopping potential", "threshold", "intensity", "frequency", "work function", "de broglie", "einstein"),
            ),
        )
    }

    private val fullIndex: List<NcertKnowledgeEntry> by lazy {
        val syllabusByTitle = FullNtaSyllabus.allChapters.associateBy { it.title.lowercase() }

        val vaultEntries = FormulaVaultData.builtInCards.map { card ->
            val matchedChapter = syllabusByTitle[card.chapter.lowercase()]
                ?: FullNtaSyllabus.allChapters.firstOrNull {
                    it.subject == card.subject &&
                        (card.chapter.lowercase().contains(it.title.lowercase().take(10)) ||
                            it.title.lowercase().contains(card.chapter.lowercase().take(10)))
                }
            val srcUrl = matchedChapter?.directPdfUrl ?: FullNtaSyllabus.OFFICIAL_NCERT_URL
            val kw = tokenize("${card.title} ${card.chapter} ${card.expression} ${card.unitsOrReagent} ${card.trapNote}")
            NcertKnowledgeEntry(
                id = "vault_${card.id}",
                subject = card.subject,
                classLevel = matchedChapter?.classLevel ?: 11,
                chapter = card.chapter,
                topic = card.kind.label,
                subtopic = card.title,
                keyFactOrFormula = "${card.expression} (${card.unitsOrReagent})",
                definition = card.trick,
                trapWarning = card.trapNote,
                verifiedQa = "Key check: ${card.title} → ${card.expression}",
                officialSourceUrl = srcUrl,
                keywords = kw,
            )
        }

        val chapterEntries = FullNtaSyllabus.allChapters.map { ch ->
            val kw = tokenize("${ch.title} ${ch.unitName} ${ch.trapHint} ${ch.subject.label}")
            NcertKnowledgeEntry(
                id = "ch_${ch.id}",
                subject = ch.subject,
                classLevel = ch.classLevel,
                chapter = ch.title,
                topic = ch.unitName,
                subtopic = "NCERT Class ${ch.classLevel} Ch ${ch.chapterNo} (${ch.bookPart})",
                keyFactOrFormula = ch.trapHint,
                definition = "Official rationalized NEET-UG chapter (${ch.subject.label}, Class ${ch.classLevel}).",
                trapWarning = ch.trapHint,
                verifiedQa = "Official NCERT PDF: ${ch.directPdfUrl}",
                officialSourceUrl = ch.directPdfUrl,
                keywords = kw,
            )
        }

        verifiedDefinitionsAndQa + vaultEntries + chapterEntries
    }

    /** Classify student prompt so the Multi-AI Router selects the strongest free model. */
    fun classifyTask(prompt: String, hasImage: Boolean): AiTaskKind {
        if (hasImage) return AiTaskKind.VISION
        val lower = prompt.lowercase()
        val hasNumbersOrCalc = Regex("\\d+\\s*(m/s|km/h|n\\b|j\\b|v\\b|a\\b|Ω|ohm|ev|kg|cm|mm|k\\b|°c|hz|mol|atm|pa)").containsMatchIn(lower)
        val physicsHints = listOf(
            "velocity", "acceleration", "force", "torque", "capacitor", "resistor", "lcr", "lens",
            "mirror", "projectile", "friction", "gravity", "bohr", "photoelectric", "numeric", "calculate",
            "find the value", "ohm", "gauss", "magnetic", "flux", "shm", "pendulum", "wavelength", "frequency",
        )
        val chemHints = listOf(
            "reaction", "mechanism", "aldol", "cannizzaro", "reimer", "kolbe", "sn1", "sn2", "iupac",
            "nernst", "molarity", "molality", "ph", "buffer", "arrhenius", "half-life", "ligand",
            "hybridization", "enthalpy", "oxidation", "alkene", "phenol", "amine", "equation", "reagent",
        )
        val bioHints = listOf(
            "ncert", "mitosis", "meiosis", "dna", "rna", "atp", "krebs", "glycolysis", "photosynthesis",
            "hormone", "auxin", "ecg", "gfr", "nephron", "lung", "genetics", "mendel", "hardy",
            "kingdom", "algae", "enzyme", "rubisco", "codon", "transcription", "ecosystem", "plasmodium",
        )
        return when {
            (physicsHints.any { it in lower } && (hasNumbersOrCalc || "solve" in lower || "derive" in lower)) -> AiTaskKind.PHYSICS_NUMERICAL
            chemHints.any { it in lower } -> AiTaskKind.CHEMISTRY_REACTION
            bioHints.any { it in lower } -> AiTaskKind.BIOLOGY_NCERT
            prompt.length < 95 && !hasNumbersOrCalc -> AiTaskKind.FAST
            else -> AiTaskKind.GENERAL
        }
    }

    /** Retrieve up to [maxItems] verified NCERT RAG entries matching the student's query. */
    fun retrieveRelevantContext(
        query: String,
        preferredSubject: NeetSubject = NeetSubject.GENERAL,
        maxItems: Int = 3,
    ): List<NcertKnowledgeEntry> {
        val tokens = tokenize(query)
        if (tokens.isEmpty()) return emptyList()

        return fullIndex
            .asSequence()
            .map { entry ->
                var score = 0
                for (t in tokens) {
                    if (entry.keywords.contains(t)) score += 3
                    if (entry.chapter.lowercase().contains(t)) score += 2
                    if (entry.subtopic.lowercase().contains(t)) score += 2
                }
                if (preferredSubject != NeetSubject.GENERAL && entry.subject == preferredSubject) {
                    score += 2
                }
                if (entry.id.startsWith("rag_") || entry.id.startsWith("vault_")) {
                    score += 1 // prefer curated facts/formulas over chapter metadata
                }
                entry to score
            }
            .filter { it.second >= 3 }
            .sortedByDescending { it.second }
            .take(maxItems)
            .map { it.first }
            .toList()
    }

    /** Build a compact, token-saving RAG + Verification block to inject before answering. */
    fun buildVerifiedPromptPrefix(
        query: String,
        preferredSubject: NeetSubject = NeetSubject.GENERAL,
        hasImage: Boolean = false,
    ): String {
        val matches = retrieveRelevantContext(query, preferredSubject, maxItems = 3)
        val task = classifyTask(query, hasImage)
        val sb = StringBuilder()
        if (matches.isNotEmpty()) {
            sb.append("[VERIFIED NCERT KNOWLEDGE CONTEXT — use as anchor, do NOT invent page numbers or fake quotes]:\n")
            matches.forEachIndexed { idx, e ->
                sb.append("${idx + 1}. Class ${e.classLevel} ${e.subject.label} | ${e.chapter} — ${e.subtopic}\n")
                sb.append("   Fact/Formula: ${e.keyFactOrFormula}\n")
                if (e.trapWarning.isNotBlank()) sb.append("   Trap: ${e.trapWarning}\n")
                sb.append("   Official Source: ${e.officialSourceUrl}\n")
            }
            sb.append("\n")
        }
        sb.append(
            "[ACCURACY CHECKLIST (${task.label})]: " +
                "Verify Physics formulas/signs/SI units, Chemistry balanced equations/reagents, and Biology NCERT facts; " +
                "check all 4 options on MCQs; start simple (beginner intuition) then reach NEET level; " +
                "never invent NCERT page numbers or fake lines; if unsure, explicitly state uncertainty.\n"
        )
        return sb.toString()
    }

    val totalIndexedEntries: Int
        get() = fullIndex.size

    private fun tokenize(text: String): Set<String> {
        val stop = setOf(
            "the", "and", "for", "with", "what", "why", "how", "from", "into", "this", "that",
            "are", "was", "were", "can", "will", "not", "kya", "hai", "hain", "mein", "aur", "kaise",
            "explain", "give", "solve", "find", "please", "tell", "about", "which", "when", "does",
        )
        return Regex("[a-zA-Z0-9α-ωΑ-Ω°]+")
            .findAll(text.lowercase())
            .map { it.value }
            .filter { it.length >= 2 && it !in stop }
            .toSet()
    }
}
