package com.example.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class TopicTestDifficulty(
    val label: String,
    val hindiLabel: String,
    val badge: String,
    val promptInstruction: String,
) {
    NEET_STANDARD(
        label = "NEET Standard",
        hindiLabel = "NEET लेवल",
        badge = "NEET",
        promptInstruction = "Match official NTA NEET-UG difficulty: crisp NCERT line-based conceptual MCQs with realistic exam distractors.",
    ),
    HARD_CONCEPTUAL(
        label = "Hard Conceptual",
        hindiLabel = "कठिन कॉन्सेप्ट",
        badge = "HARD",
        promptInstruction = "Hard NEET level: go deeper than recall. Test why-not logic, multi-statement exceptions, graph/sign flips, tricky phrasing, and classic student misconceptions. Make distractors look very tempting.",
    ),
    AIIMS_ABOVE_NEET(
        label = "AIIMS / Above-NEET",
        hindiLabel = "AIIMS / हाई लेवल",
        badge = "AIIMS+",
        promptInstruction = "Above-NEET / AIIMS-level rigor: multi-concept integration, subtle NCERT boundary cases, multi-step numerical/logical deductions, misleading extreme words ('always', 'only', 'never'), and deep Assertion-Reason causality traps. Every distractor must correspond to a genuine conceptual mistake.",
    ),
}

enum class TopicTestAngle(
    val label: String,
    val shortLabel: String,
    val promptGuide: String,
) {
    CONCEPT_WHY(
        label = "Concept & Why",
        shortLabel = "Why / Logic",
        promptGuide = "Ask 'why' or 'which mechanism explains' to test root understanding instead of rote memory.",
    ),
    ASSERTION_REASON(
        label = "Assertion–Reason",
        shortLabel = "A–R",
        promptGuide = "Format with 'Assertion (A): ... Reason (R): ...' and standard 4 options testing BOTH truth AND whether R is the correct explanation of A.",
    ),
    STATEMENT_1_2(
        label = "Statement I / II",
        shortLabel = "Stmt I/II",
        promptGuide = "Format with 'Statement I: ... Statement II: ...' and 4 options (both correct, both incorrect, I correct II incorrect, I incorrect II correct).",
    ),
    CHOOSE_INCORRECT(
        label = "Choose INCORRECT",
        shortLabel = "Incorrect",
        promptGuide = "Ask which statement/option is INCORRECT, FALSE, or NOT true — bury the error in one subtle word, sign, unit, or NCERT exception.",
    ),
    NUMERICAL_GRAPH(
        label = "Numerical / Graph",
        shortLabel = "Numerical",
        promptGuide = "Include calculation, ratio, order/trend, or described graph/plot interpretation with unit/sign traps (for Biology, use quantitative genetics, ECG intervals, water potential, or biomass ratios).",
    ),
    MATCH_COLUMN(
        label = "Match-the-Column",
        shortLabel = "Match",
        promptGuide = "Format compactly as Column I (P, Q, R, S) vs Column II (1, 2, 3, 4) with 4 coded matching options.",
    ),
    CLINICAL_APPLIED(
        label = "Applied / Case",
        shortLabel = "Applied",
        promptGuide = "Frame a fresh real-world, experimental, lab, or clinical mini-scenario and ask the student to predict the outcome using the concept.",
    ),
}

data class CustomTopicQuestion(
    val id: String = UUID.randomUUID().toString(),
    val index: Int = 0,
    val questionText: String,
    val options: List<String>,
    val correctIndex: Int,
    val angle: TopicTestAngle = TopicTestAngle.CONCEPT_WHY,
    val difficulty: TopicTestDifficulty = TopicTestDifficulty.HARD_CONCEPTUAL,
    val explanation: String = "",
    val trapNote: String = "",
    val shortcut: String = "",
    val ncertRef: String = "",
    val subTopic: String = "",
)

data class SavedCustomTopicTest(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val subject: NeetSubject,
    val classLevelFilter: Int, // 0 = Both, 11, 12
    val chapterTitle: String,
    val microTopic: String,
    val difficulty: TopicTestDifficulty,
    val selectedAngles: List<TopicTestAngle>,
    val requestedCount: Int,
    val questions: List<CustomTopicQuestion>,
    val answers: Map<Int, Int> = emptyMap(),
    val markedReview: Set<Int> = emptySet(),
    val elapsedSeconds: Int = 0,
    val submitted: Boolean = false,
    val engineSummary: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
) {
    val answeredCount: Int get() = answers.size
    val maxScore: Int get() = questions.size * 4
    val correctCount: Int
        get() = questions.indices.count { i -> answers[i] == questions[i].correctIndex }
    val wrongCount: Int
        get() = questions.indices.count { i -> answers.containsKey(i) && answers[i] != questions[i].correctIndex }
    val skippedCount: Int
        get() = (questions.size - answers.size).coerceAtLeast(0)
    val score: Int get() = (correctCount * 4) - wrongCount
    val accuracyPercent: Int
        get() = if (answeredCount == 0) 0 else ((correctCount * 100f) / answeredCount).toInt()
}

object TopicSubtopicsCatalog {
    private val map: Map<String, List<String>> = mapOf(
        // Physics
        "phy_electrostatics" to listOf(
            "Coulomb's Law & Superposition",
            "Electric Field & Dipole Torque",
            "Gauss's Law & Zero-Flux Traps",
            "Potential vs Field & Equipotentials",
            "Conductors, Cavities & Shielding",
            "Capacitors, Dielectrics & Energy Loss",
        ),
        "phy_current" to listOf(
            "Drift Velocity & Temperature Coeff",
            "Kirchhoff's Laws & Symmetry Circuits",
            "Cells in Series/Parallel & Max Power",
            "Wheatstone Bridge & Meter Bridge",
            "Power, Bulbs & Fuse Traps",
        ),
        "phy_thermo" to listOf(
            "Sign Convention & First Law",
            "Isothermal, Adiabatic & Polytropic Graphs",
            "Carnot Engine & Efficiency",
            "Degrees of Freedom & RMS Speed",
            "Mean Free Path & Pressure Formula",
        ),
        "phy_optics" to listOf(
            "Mirror & Lens Formula Sign Traps",
            "Refraction, TIR & Liquid-Immersed Lens",
            "Prism Deviation & Dispersion",
            "YDSE Fringe Width & Thin Film Shift",
            "Diffraction & Polarization (Brewster)",
        ),
        "phy_modern" to listOf(
            "Photoelectric Effect & Stopping Potential",
            "de Broglie Wavelength Ratios",
            "Bohr Model Energy & Spectral Lines",
            "Binding Energy Curve & Nuclear Stability",
            "Mass Defect, Fission & Fusion",
        ),
        "phy_rotational" to listOf(
            "Moment of Inertia & Axis Theorems",
            "Torque & Angular Momentum Conservation",
            "Rolling Motion & Friction Direction",
            "Toppling vs Sliding Conditions",
        ),
        "phy_semiconductors" to listOf(
            "Intrinsic vs Extrinsic (Neutrality Trap)",
            "p-n Junction Biasing & Barrier Potential",
            "Zener Diode & Rectifier Ripple",
            "Logic Gates & Boolean Simplification",
        ),
        // Chemistry
        "chem_bonding" to listOf(
            "VSEPR Geometry & Bent/Lone-Pair Traps",
            "Hybridization & Bond Angle Orders",
            "Dipole Moment Exceptions (NH3 vs NF3)",
            "MOT Bond Order & Magnetic Nature",
            "Hydrogen Bonding & Boiling Points",
        ),
        "chem_coord" to listOf(
            "IUPAC Naming & Coordination Number",
            "VBT Hybridization & Inner/Outer Orbital",
            "CFT Splitting (Δo vs P) & Spin-Only μ",
            "Geometrical & Optical Isomerism",
            "Synergic Bonding in Metal Carbonyls",
        ),
        "chem_dblock" to listOf(
            "Electronic Config & Oxidation State Traps",
            "Lanthanoid Contraction & Atomic Radii",
            "KMnO4 / K2Cr2O7 Oxidizing Reactions",
            "Magnetic Moment & Colored Ions",
            "Alloy & Interstitial Compounds",
        ),
        "chem_equil" to listOf(
            "Kp vs Kc & Degree of Dissociation",
            "Le Chatelier Pressure/Inert Gas Traps",
            "pH of Very Dilute Acid/Base (10^-8 M)",
            "Buffer Solutions & Henderson Equation",
            "Salt Hydrolysis & Ksp Precipitation",
        ),
        "chem_electro" to listOf(
            "Nernst Equation & log(Q) Factor",
            "Faraday's Laws & Charge Calculations",
            "Kohlrausch Law & Λm vs √C Plots",
            "Electrolysis Products (Dilute vs Conc)",
            "Batteries, Fuel Cells & Corrosion",
        ),
        "chem_goc" to listOf(
            "Inductive, Resonance & Hyperconjugation",
            "Aromaticity & Anti-Aromaticity Rules",
            "Carbocation Stability & Rearrangements",
            "Acidic & Basic Strength Orders",
            "Stereoisomerism, R/S & E/Z Traps",
        ),
        "chem_carbonyl" to listOf(
            "Nucleophilic Addition Reactivity Order",
            "Aldol vs Cross-Aldol vs Cannizzaro",
            "Tollens, Fehling, Iodoform Tests",
            "Oxidation/Reduction Selective Reagents",
            "Carboxylic Acid Acidity & HVZ Reaction",
        ),
        // Biology
        "bio_cell_cycle" to listOf(
            "G1, S, G2 DNA (2C→4C) vs Ploidy (2n)",
            "Mitosis Phases & Spindle Traps",
            "Meiosis I Prophase I (Lepto→Diakinesis)",
            "Crossing Over & Chiasmata Timing",
            "Significance & Checkpoints",
        ),
        "bio_photosynth" to listOf(
            "Light Reaction, PS-I vs PS-II & Z-Scheme",
            "Cyclic vs Non-Cyclic Photophosphorylation",
            "Chemiosmotic Hypothesis (Proton Gradient)",
            "Calvin Cycle (C3) ATP/NADPH Math",
            "C4 Hatch-Slack & Photorespiration",
        ),
        "bio_molecular" to listOf(
            "DNA Packaging, Hershey-Chase & Meselson",
            "Replication Fork (Leading vs Lagging)",
            "Transcription Strand Polarity & Splicing",
            "Genetic Code Properties & Wobble",
            "Lac Operon (Inducer / Repressor Traps)",
        ),
        "bio_genetics" to listOf(
            "Monohybrid / Dihybrid Ratios & Test Cross",
            "Incomplete Dominance vs Codominance",
            "Linkage, Recombination & Gene Mapping",
            "Sex Determination & Pedigree Analysis",
            "Mendelian vs Chromosomal Disorders",
        ),
        "bio_biotech" to listOf(
            "Restriction Enzymes & Palindromic Sites",
            "pBR322 Selectable Markers (BamHI/PstI)",
            "Gel Electrophoresis & DNA Extraction",
            "PCR Steps (Denature, Anneal, Extend)",
            "Bioreactors & Downstream Processing",
        ),
        "bio_human_repro" to listOf(
            "Spermatogenesis vs Oogenesis (Meiosis II)",
            "Menstrual Cycle Hormone Peaks (LH/FSH)",
            "Fertilization, Capacitation & Cleavage",
            "Implantation, Placenta & Hormones",
            "Parturition & Lactation Reflex",
        ),
        "bio_cardiac" to listOf(
            "ABO / Rh Blood Grouping & Coagulation",
            "Cardiac Cycle Duration (0.8s Phases)",
            "SA/AV Node & Conduction Pathway",
            "ECG Waves (P, QRS, T-end Traps)",
            "Double Circulation & Cardiac Output",
        ),
        "bio_neural" to listOf(
            "Resting vs Action Potential (Na+/K+ Pump)",
            "Synaptic Transmission (Chemical vs Elec)",
            "Brain Parts (Thalamus, Pons, Cerebellum)",
            "Reflex Arc & ANS Balance",
        ),
    )

    fun subTopicsFor(chapterId: String): List<String> = map[chapterId].orEmpty()
}

class CustomTopicTestStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _savedTests = MutableStateFlow(loadTests())
    val savedTests: StateFlow<List<SavedCustomTopicTest>> = _savedTests.asStateFlow()

    fun saveTest(test: SavedCustomTopicTest) {
        val current = _savedTests.value.filterNot { it.id == test.id }
        val next = (listOf(test) + current).take(MAX_SAVED_TESTS)
        _savedTests.value = next
        persist(next)
    }

    fun deleteTest(id: String) {
        val next = _savedTests.value.filterNot { it.id == id }
        _savedTests.value = next
        persist(next)
    }

    private fun persist(list: List<SavedCustomTopicTest>) {
        val arr = JSONArray()
        for (t in list) {
            val qArr = JSONArray()
            for (q in t.questions) {
                val optArr = JSONArray()
                q.options.forEach { optArr.put(it) }
                qArr.put(
                    JSONObject()
                        .put("id", q.id)
                        .put("index", q.index)
                        .put("questionText", q.questionText)
                        .put("options", optArr)
                        .put("correctIndex", q.correctIndex)
                        .put("angle", q.angle.name)
                        .put("difficulty", q.difficulty.name)
                        .put("explanation", q.explanation)
                        .put("trapNote", q.trapNote)
                        .put("shortcut", q.shortcut)
                        .put("ncertRef", q.ncertRef)
                        .put("subTopic", q.subTopic)
                )
            }
            val ansObj = JSONObject()
            t.answers.forEach { (k, v) -> ansObj.put(k.toString(), v) }
            val revArr = JSONArray()
            t.markedReview.forEach { revArr.put(it) }
            val anglesArr = JSONArray()
            t.selectedAngles.forEach { anglesArr.put(it.name) }

            arr.put(
                JSONObject()
                    .put("id", t.id)
                    .put("title", t.title)
                    .put("subject", t.subject.name)
                    .put("classLevelFilter", t.classLevelFilter)
                    .put("chapterTitle", t.chapterTitle)
                    .put("microTopic", t.microTopic)
                    .put("difficulty", t.difficulty.name)
                    .put("selectedAngles", anglesArr)
                    .put("requestedCount", t.requestedCount)
                    .put("questions", qArr)
                    .put("answers", ansObj)
                    .put("markedReview", revArr)
                    .put("elapsedSeconds", t.elapsedSeconds)
                    .put("submitted", t.submitted)
                    .put("engineSummary", t.engineSummary)
                    .put("createdAtMs", t.createdAtMs)
            )
        }
        prefs.edit { putString(KEY_SAVED_TESTS, arr.toString()) }
    }

    private fun loadTests(): List<SavedCustomTopicTest> {
        val raw = prefs.getString(KEY_SAVED_TESTS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val qArr = o.optJSONArray("questions") ?: JSONArray()
                    val qs = buildList {
                        for (j in 0 until qArr.length()) {
                            val qo = qArr.optJSONObject(j) ?: continue
                            val optArr = qo.optJSONArray("options") ?: JSONArray()
                            val opts = buildList {
                                for (k in 0 until optArr.length()) add(optArr.optString(k))
                            }
                            if (opts.size < 4) continue
                            add(
                                CustomTopicQuestion(
                                    id = qo.optString("id", UUID.randomUUID().toString()),
                                    index = qo.optInt("index", j),
                                    questionText = qo.optString("questionText"),
                                    options = opts.take(4),
                                    correctIndex = qo.optInt("correctIndex", 0).coerceIn(0, 3),
                                    angle = runCatching {
                                        TopicTestAngle.valueOf(qo.optString("angle"))
                                    }.getOrDefault(TopicTestAngle.CONCEPT_WHY),
                                    difficulty = runCatching {
                                        TopicTestDifficulty.valueOf(qo.optString("difficulty"))
                                    }.getOrDefault(TopicTestDifficulty.HARD_CONCEPTUAL),
                                    explanation = qo.optString("explanation"),
                                    trapNote = qo.optString("trapNote"),
                                    shortcut = qo.optString("shortcut"),
                                    ncertRef = qo.optString("ncertRef"),
                                    subTopic = qo.optString("subTopic"),
                                )
                            )
                        }
                    }
                    if (qs.isEmpty()) continue
                    val ansObj = o.optJSONObject("answers") ?: JSONObject()
                    val ansMap = mutableMapOf<Int, Int>()
                    ansObj.keys().forEach { key ->
                        key.toIntOrNull()?.let { idx -> ansMap[idx] = ansObj.optInt(key, 0) }
                    }
                    val revArr = o.optJSONArray("markedReview") ?: JSONArray()
                    val revSet = buildSet {
                        for (j in 0 until revArr.length()) add(revArr.optInt(j))
                    }
                    val angArr = o.optJSONArray("selectedAngles") ?: JSONArray()
                    val angles = buildList {
                        for (j in 0 until angArr.length()) {
                            runCatching { TopicTestAngle.valueOf(angArr.optString(j)) }
                                .getOrNull()?.let(::add)
                        }
                    }.ifEmpty { TopicTestAngle.entries.toList() }

                    add(
                        SavedCustomTopicTest(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            title = o.optString("title", "Custom Topic Test"),
                            subject = NeetSubject.fromRaw(o.optString("subject")),
                            classLevelFilter = o.optInt("classLevelFilter", 0),
                            chapterTitle = o.optString("chapterTitle"),
                            microTopic = o.optString("microTopic"),
                            difficulty = runCatching {
                                TopicTestDifficulty.valueOf(o.optString("difficulty"))
                            }.getOrDefault(TopicTestDifficulty.HARD_CONCEPTUAL),
                            selectedAngles = angles,
                            requestedCount = o.optInt("requestedCount", qs.size),
                            questions = qs,
                            answers = ansMap,
                            markedReview = revSet,
                            elapsedSeconds = o.optInt("elapsedSeconds", 0),
                            submitted = o.optBoolean("submitted", false),
                            engineSummary = o.optString("engineSummary"),
                            createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis()),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        private const val PREFS_NAME = "prof_neet_custom_topic_tests_v1"
        private const val KEY_SAVED_TESTS = "saved_tests_json"
        private const val MAX_SAVED_TESTS = 8
    }
}
