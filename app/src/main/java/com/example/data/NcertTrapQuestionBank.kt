package com.example.data

enum class TrapFormat(val label: String) {
    STATEMENT_1_2("Statement I & II"),
    ASSERTION_REASON("Assertion–Reason"),
    CHOOSE_INCORRECT("Choose INCORRECT"),
    MATCH_COLUMN("Match the Column"),
    CONCEPT_TRAP("High-Yield Trap"),
}

data class NcertTrapQuestion(
    val id: String,
    val subject: NeetSubject,
    val chapter: String,
    val format: TrapFormat,
    val question: String,
    val options: List<String>,
    val correctIndex: Int, // 0..3
    val ncertRef: String,
    val trapAlert: String,
    val explanation: String,
)

/**
 * Curated high-accuracy NCERT trap bank (2025+ NTA style).
 * Every item explicitly cites its NCERT chapter reference — zero invented page numbers.
 */
object NcertTrapQuestionBank {
    val questions: List<NcertTrapQuestion> = listOf(
        // BIOLOGY — STATEMENT / A-R / INCORRECT / MATCH
        NcertTrapQuestion(
            id = "bio_st_1",
            subject = NeetSubject.BIOLOGY,
            chapter = "Cell: The Unit of Life",
            format = TrapFormat.STATEMENT_1_2,
            question = "Statement I: Both mitochondria and chloroplasts are semi-autonomous organelles containing circular dsDNA.\nStatement II: Both contain 80S ribosomes inside their matrix/stroma.",
            options = listOf(
                "Both Statement I and II are correct",
                "Statement I is correct, Statement II is incorrect",
                "Statement I is incorrect, Statement II is correct",
                "Both Statement I and II are incorrect",
            ),
            correctIndex = 1,
            ncertRef = "Class 11 Bio, Ch 8 (Cell: The Unit of Life)",
            trapAlert = "80S vs 70S ribosome trap! Mitochondria & chloroplasts have 70S ribosomes (prokaryotic origin).",
            explanation = "Mitochondria and chloroplasts possess circular dsDNA, RNA, and 70S ribosomes (not 80S), supporting endosymbiotic theory.",
        ),
        NcertTrapQuestion(
            id = "bio_ar_1",
            subject = NeetSubject.BIOLOGY,
            chapter = "Molecular Basis of Inheritance",
            format = TrapFormat.ASSERTION_REASON,
            question = "Assertion (A): The genetic code is degenerate.\nReason (R): Most amino acids are coded by more than one codon.",
            options = listOf(
                "Both (A) and (R) are true and (R) is the correct explanation of (A)",
                "Both (A) and (R) are true but (R) is NOT the correct explanation of (A)",
                "(A) is true but (R) is false",
                "(A) is false but (R) is true",
            ),
            correctIndex = 0,
            ncertRef = "Class 12 Bio, Ch 6 (Molecular Basis of Inheritance)",
            trapAlert = "Remember exceptions: AUG (Met) and UGG (Trp) have only ONE codon each.",
            explanation = "Because 61 sense codons code for 20 amino acids, most amino acids have multiple codons — this property is called degeneracy.",
        ),
        NcertTrapQuestion(
            id = "bio_inc_1",
            subject = NeetSubject.BIOLOGY,
            chapter = "Human Reproduction",
            format = TrapFormat.CHOOSE_INCORRECT,
            question = "Choose the INCORRECT statement regarding spermatogenesis:",
            options = listOf(
                "It starts at puberty due to significant increase in GnRH secretion",
                "Primary spermatocytes are diploid (2n) and undergo meiosis I",
                "Secondary spermatocytes have 46 chromosomes each",
                "Spermiogenesis transforms spermatids into spermatozoa",
            ),
            correctIndex = 2,
            ncertRef = "Class 12 Bio, Ch 3 (Human Reproduction)",
            trapAlert = "Word swap: Secondary spermatocytes are haploid (n = 23 chromosomes), NOT 46!",
            explanation = "After meiosis I, primary spermatocytes (2n = 46) form haploid secondary spermatocytes (n = 23).",
        ),
        NcertTrapQuestion(
            id = "bio_st_2",
            subject = NeetSubject.BIOLOGY,
            chapter = "Photosynthesis in Higher Plants",
            format = TrapFormat.STATEMENT_1_2,
            question = "Statement I: In C4 plants, primary CO2 fixation occurs in mesophyll cells by PEP carboxylase.\nStatement II: Bundle sheath cells lack PEPcase and contain RuBisCO.",
            options = listOf(
                "Both Statement I and II are correct",
                "Statement I is correct, Statement II is incorrect",
                "Statement I is incorrect, Statement II is correct",
                "Both Statement I and II are incorrect",
            ),
            correctIndex = 0,
            ncertRef = "Class 11 Bio, Ch 13 (Photosynthesis in Higher Plants)",
            trapAlert = "Enzyme location swap is asked every alternate NEET year — keep Mesophyll=PEPcase, Bundle Sheath=RuBisCO locked!",
            explanation = "C4 Kranz anatomy separates enzymes: mesophyll cells have PEPcase (no RuBisCO); bundle sheath cells have RuBisCO (no PEPcase).",
        ),
        NcertTrapQuestion(
            id = "bio_mat_1",
            subject = NeetSubject.BIOLOGY,
            chapter = "Biotechnology: Principles & Processes",
            format = TrapFormat.MATCH_COLUMN,
            question = "Match enzyme with role:\n(A) Restriction endonuclease  (B) DNA ligase  (C) Taq polymerase  (D) Alkaline phosphatase\n1. Prevents vector self-ligation  2. Molecular glue  3. Molecular scissors  4. Thermostable PCR enzyme",
            options = listOf(
                "A-3, B-2, C-4, D-1",
                "A-2, B-3, C-4, D-1",
                "A-3, B-1, C-2, D-4",
                "A-4, B-2, C-3, D-1",
            ),
            correctIndex = 0,
            ncertRef = "Class 12 Bio, Ch 11 (Biotechnology: Principles)",
            trapAlert = "Don't confuse Taq polymerase (Thermus aquaticus) with reverse transcriptase.",
            explanation = "Restriction endonuclease cuts DNA at palindromic sites (3), ligase joins ends (2), Taq extends primers at 72°C (4), alkaline phosphatase removes 5' phosphate to prevent self-ligation (1).",
        ),
        NcertTrapQuestion(
            id = "bio_inc_2",
            subject = NeetSubject.BIOLOGY,
            chapter = "Body Fluids and Circulation",
            format = TrapFormat.CHOOSE_INCORRECT,
            question = "Select the INCORRECT statement about human heart & ECG:",
            options = listOf(
                "P-wave represents depolarisation of both atria",
                "QRS complex represents ventricular depolarisation",
                "T-wave represents repolarisation of atria",
                "First heart sound 'lub' is due to closure of AV valves",
            ),
            correctIndex = 2,
            ncertRef = "Class 11 Bio, Ch 18 (Body Fluids and Circulation)",
            trapAlert = "T-wave is ventricular REPOLARISATION (return to normal state), NOT atrial!",
            explanation = "In ECG: P = atrial depolarisation, QRS = ventricular depolarisation, T = ventricular repolarisation.",
        ),
        NcertTrapQuestion(
            id = "bio_ar_2",
            subject = NeetSubject.BIOLOGY,
            chapter = "Cell Cycle & Division",
            format = TrapFormat.ASSERTION_REASON,
            question = "Assertion (A): During S-phase of interphase in animal cells, both DNA amount and chromosome number double.\nReason (R): DNA replication and centriole duplication occur in S-phase.",
            options = listOf(
                "Both (A) and (R) are true and (R) is correct explanation",
                "Both (A) and (R) are true but (R) is NOT correct explanation",
                "(A) is true but (R) is false",
                "(A) is false but (R) is true",
            ),
            correctIndex = 3,
            ncertRef = "Class 11 Bio, Ch 10 (Cell Cycle and Cell Division)",
            trapAlert = "Classic NEET trap: DNA doubles (2C → 4C) in S-phase, chromosome NUMBER stays 2n!",
            explanation = "S-phase duplicates DNA (in nucleus) and centriole (in cytoplasm), but chromosome count stays the same (2n → 2n).",
        ),
        NcertTrapQuestion(
            id = "bio_st_3",
            subject = NeetSubject.BIOLOGY,
            chapter = "Neural Control & Coordination",
            format = TrapFormat.STATEMENT_1_2,
            question = "Statement I: At resting membrane potential, the axonal membrane is more permeable to K+ than Na+.\nStatement II: The Na+/K+ pump transports 3 Na+ inwards and 2 K+ outwards per ATP.",
            options = listOf(
                "Both Statement I and II are correct",
                "Statement I is correct, Statement II is incorrect",
                "Statement I is incorrect, Statement II is correct",
                "Both Statement I and II are incorrect",
            ),
            correctIndex = 1,
            ncertRef = "Class 11 Bio, Ch 21 (Neural Control & Coordination)",
            trapAlert = "Direction flipped! Na+/K+ pump sends 3 Na+ OUTWARDS and 2 K+ INWARDS.",
            explanation = "Resting membrane is comparatively more permeable to K+ and nearly impermeable to Na+. The pump exports 3 Na+ and imports 2 K+.",
        ),

        // CHEMISTRY
        NcertTrapQuestion(
            id = "chem_st_1",
            subject = NeetSubject.CHEMISTRY,
            chapter = "Chemical Bonding",
            format = TrapFormat.STATEMENT_1_2,
            question = "Statement I: Both BF3 and NH3 are tetrahedral in shape.\nStatement II: BF3 is trigonal planar (sp2) while NH3 is trigonal pyramidal (sp3 with 1 lone pair).",
            options = listOf(
                "Both Statement I and II are correct",
                "Statement I is correct, Statement II is incorrect",
                "Statement I is incorrect, Statement II is correct",
                "Both Statement I and II are incorrect",
            ),
            correctIndex = 2,
            ncertRef = "Class 11 Chem, Ch 4 (Chemical Bonding)",
            trapAlert = "Never confuse electron-pair geometry with molecular shape!",
            explanation = "BF3 has 3 bond pairs, 0 lone pairs → trigonal planar (120°). NH3 has 3 bond pairs, 1 lone pair → pyramidal (~107°).",
        ),
        NcertTrapQuestion(
            id = "chem_ar_1",
            subject = NeetSubject.CHEMISTRY,
            chapter = "Thermodynamics",
            format = TrapFormat.ASSERTION_REASON,
            question = "Assertion (A): For an isothermal reversible expansion of an ideal gas, ΔU = 0.\nReason (R): Internal energy of an ideal gas depends only on temperature.",
            options = listOf(
                "Both (A) and (R) are true and (R) is the correct explanation of (A)",
                "Both (A) and (R) are true but (R) is NOT the correct explanation of (A)",
                "(A) is true but (R) is false",
                "(A) is false but (R) is true",
            ),
            correctIndex = 0,
            ncertRef = "Class 11 Chem, Ch 6 (Thermodynamics)",
            trapAlert = "Chemistry uses ΔU = q + w (work done ON system is +w), opposite of Physics!",
            explanation = "Since T is constant in an isothermal process and U = f(T) for an ideal gas, ΔU = 0 and therefore q = −w.",
        ),
        NcertTrapQuestion(
            id = "chem_inc_1",
            subject = NeetSubject.CHEMISTRY,
            chapter = "d- and f-Block Elements",
            format = TrapFormat.CHOOSE_INCORRECT,
            question = "Choose the INCORRECT statement regarding transition elements:",
            options = listOf(
                "Zn, Cd, and Hg are not regarded as transition elements",
                "KMnO4 is purple due to d–d transition of Mn7+",
                "Lanthanoid contraction explains why Zr and Hf have similar radii",
                "Cr has electronic configuration [Ar] 3d5 4s1",
            ),
            correctIndex = 1,
            ncertRef = "Class 12 Chem, Ch 8 (d- and f-Block Elements)",
            trapAlert = "Mn7+ is d0! KMnO4 is purple due to charge transfer (LMCT), NOT d–d transition.",
            explanation = "With zero d-electrons, MnO4⁻ cannot undergo d–d transition; its intense purple colour comes from ligand-to-metal charge transfer.",
        ),
        NcertTrapQuestion(
            id = "chem_st_2",
            subject = NeetSubject.CHEMISTRY,
            chapter = "Aldehydes, Ketones & Acids",
            format = TrapFormat.STATEMENT_1_2,
            question = "Statement I: Benzaldehyde gives a positive Tollens' test.\nStatement II: Benzaldehyde gives a positive Fehling's test.",
            options = listOf(
                "Both Statement I and II are correct",
                "Statement I is correct, Statement II is incorrect",
                "Statement I is incorrect, Statement II is correct",
                "Both Statement I and II are incorrect",
            ),
            correctIndex = 1,
            ncertRef = "Class 12 Chem, Ch 12 (Aldehydes, Ketones & Carboxylic Acids)",
            trapAlert = "Aromatic aldehydes (like benzaldehyde) give Tollens' test ONLY — NO Fehling's test!",
            explanation = "Fehling's reagent is a weaker oxidising agent than Tollens' reagent, so aromatic aldehydes do not respond to Fehling's solution.",
        ),
        NcertTrapQuestion(
            id = "chem_mat_1",
            subject = NeetSubject.CHEMISTRY,
            chapter = "Coordination Compounds",
            format = TrapFormat.MATCH_COLUMN,
            question = "Match complex with property:\n(A) [Ni(CN)4]2−  (B) [NiCl4]2−  (C) [Fe(CN)6]4−  (D) [CoF6]3−\n1. Square planar, diamagnetic  2. Tetrahedral, paramagnetic  3. Octahedral, diamagnetic (d2sp3)  4. Outer orbital, paramagnetic (sp3d2)",
            options = listOf(
                "A-1, B-2, C-3, D-4",
                "A-2, B-1, C-3, D-4",
                "A-1, B-3, C-2, D-4",
                "A-4, B-2, C-1, D-3",
            ),
            correctIndex = 0,
            ncertRef = "Class 12 Chem, Ch 9 (Coordination Compounds)",
            trapAlert = "Strong-field CN⁻ pairs electrons (dsp² / d²sp³); weak-field Cl⁻ / F⁻ leaves them unpaired!",
            explanation = "CN⁻ causes pairing: [Ni(CN)4]²⁻ is square planar diamagnetic; [Fe(CN)6]⁴⁻ is d²sp³ diamagnetic. Cl⁻/F⁻ are weak field → high spin paramagnetic.",
        ),
        NcertTrapQuestion(
            id = "chem_inc_2",
            subject = NeetSubject.CHEMISTRY,
            chapter = "Chemical Kinetics",
            format = TrapFormat.CHOOSE_INCORRECT,
            question = "Which statement is INCORRECT for a first-order reaction?",
            options = listOf(
                "Half-life t1/2 is independent of initial concentration",
                "Unit of rate constant k is s−1",
                "Graph of ln[R] vs t is a straight line with positive slope",
                "Time for 99.9% completion is ~10 times t1/2",
            ),
            correctIndex = 2,
            ncertRef = "Class 12 Chem, Ch 4 (Chemical Kinetics)",
            trapAlert = "Sign check: ln[R] = ln[R0] − kt has a NEGATIVE slope (−k)!",
            explanation = "Slope of ln[R] vs time is −k (negative). t99.9% ≈ 10 × t1/2 and t1/2 = 0.693/k are exact NCERT facts.",
        ),

        // PHYSICS
        NcertTrapQuestion(
            id = "phy_st_1",
            subject = NeetSubject.PHYSICS,
            chapter = "Dual Nature of Radiation & Matter",
            format = TrapFormat.STATEMENT_1_2,
            question = "Statement I: Increasing intensity of incident light (above threshold frequency) increases photoelectric current.\nStatement II: Increasing intensity also increases stopping potential.",
            options = listOf(
                "Both Statement I and II are correct",
                "Statement I is correct, Statement II is incorrect",
                "Statement I is incorrect, Statement II is correct",
                "Both Statement I and II are incorrect",
            ),
            correctIndex = 1,
            ncertRef = "Class 12 Phy, Ch 11 (Dual Nature of Radiation & Matter)",
            trapAlert = "Stopping potential depends ONLY on frequency (and work function), NEVER on intensity!",
            explanation = "More intensity = more photons/sec = more photocurrent. Max KE and stopping potential rise only when frequency increases.",
        ),
        NcertTrapQuestion(
            id = "phy_ar_1",
            subject = NeetSubject.PHYSICS,
            chapter = "Electrostatics & Gauss's Law",
            format = TrapFormat.ASSERTION_REASON,
            question = "Assertion (A): Net electric flux through a Gaussian surface enclosing an electric dipole is zero.\nReason (R): Electric field at every point on that Gaussian surface is zero.",
            options = listOf(
                "Both (A) and (R) are true and (R) is correct explanation",
                "Both (A) and (R) are true but (R) is NOT correct explanation",
                "(A) is true but (R) is false",
                "(A) is false but (R) is true",
            ),
            correctIndex = 2,
            ncertRef = "Class 12 Phy, Ch 1 (Electric Charges and Fields)",
            trapAlert = "Zero flux (∮E·dA = 0) does NOT imply E = 0 on the surface!",
            explanation = "Total enclosed charge q_in = +q − q = 0, so net flux is 0, even though electric field E is non-zero everywhere around the dipole.",
        ),
        NcertTrapQuestion(
            id = "phy_inc_1",
            subject = NeetSubject.PHYSICS,
            chapter = "Semiconductors & Electronics",
            format = TrapFormat.CHOOSE_INCORRECT,
            question = "Choose the INCORRECT statement about semiconductors:",
            options = listOf(
                "An n-type semiconductor is overall electrically neutral",
                "Resistance of a semiconductor decreases as temperature increases",
                "A Zener diode is normally operated in forward bias as a voltage regulator",
                "In a p-type semiconductor, holes are the majority carriers",
            ),
            correctIndex = 2,
            ncertRef = "Class 12 Phy, Ch 14 (Semiconductor Electronics)",
            trapAlert = "Zener diode regulates voltage in REVERSE breakdown region, NOT forward bias!",
            explanation = "Both n-type and p-type doped crystals are electrically neutral. Zener diodes operate in reverse bias breakdown for voltage regulation.",
        ),
        NcertTrapQuestion(
            id = "phy_st_2",
            subject = NeetSubject.PHYSICS,
            chapter = "Ray & Wave Optics",
            format = TrapFormat.STATEMENT_1_2,
            question = "Statement I: When a convex glass lens (n = 1.5) is immersed in a liquid of n = 1.7, it behaves as a diverging lens.\nStatement II: In Young's double slit experiment, fringe width increases if the apparatus is submerged in water.",
            options = listOf(
                "Both Statement I and II are correct",
                "Statement I is correct, Statement II is incorrect",
                "Statement I is incorrect, Statement II is correct",
                "Both Statement I and II are incorrect",
            ),
            correctIndex = 1,
            ncertRef = "Class 12 Phy, Ch 9–10 (Ray & Wave Optics)",
            trapAlert = "In water, wavelength λ' = λ/n decreases, so YDSE fringe width β' = β/n DECREASES!",
            explanation = "Since n_liquid (1.7) > n_glass (1.5), (n_g/n_l − 1) turns negative → convex lens diverges. In water, fringe width shrinks by factor n.",
        ),
        NcertTrapQuestion(
            id = "phy_trap_1",
            subject = NeetSubject.PHYSICS,
            chapter = "Current Electricity",
            format = TrapFormat.CONCEPT_TRAP,
            question = "Two bulbs rated (60 W, 220 V) and (100 W, 220 V) are connected in SERIES across a 220 V supply. Which bulb glows brighter?",
            options = listOf(
                "100 W bulb glows brighter",
                "60 W bulb glows brighter",
                "Both glow equally bright",
                "Neither glows at all",
            ),
            correctIndex = 1,
            ncertRef = "Class 12 Phy, Ch 3 (Current Electricity)",
            trapAlert = "In SERIES, current I is same → P = I²R → higher resistance (60 W bulb) glows brighter!",
            explanation = "R = V²/P, so the 60 W bulb has higher resistance. In series (same I), power dissipated I²R is larger in the 60 W bulb.",
        ),
        NcertTrapQuestion(
            id = "phy_mat_1",
            subject = NeetSubject.PHYSICS,
            chapter = "Rotational Motion",
            format = TrapFormat.MATCH_COLUMN,
            question = "Match moment of inertia about centre/axis:\n(A) Solid sphere  (B) Hollow sphere  (C) Solid cylinder/disc  (D) Ring\n1. MR²  2. (1/2)MR²  3. (2/5)MR²  4. (2/3)MR²",
            options = listOf(
                "A-3, B-4, C-2, D-1",
                "A-4, B-3, C-2, D-1",
                "A-3, B-2, C-4, D-1",
                "A-1, B-4, C-2, D-3",
            ),
            correctIndex = 0,
            ncertRef = "Class 11 Phy, Ch 7 (Systems of Particles & Rotational Motion)",
            trapAlert = "Smaller coefficient = faster rolling down incline (Solid sphere rolls down FIRST!).",
            explanation = "Solid sphere = 2/5 MR², Hollow sphere = 2/3 MR², Solid disc/cylinder = 1/2 MR², Ring = MR².",
        ),
    )

    fun buildMockPaper(totalTarget: Int, subjectFilter: NeetSubject? = null): List<NcertTrapQuestion> {
        val base = if (subjectFilter != null) {
            questions.filter { it.subject == subjectFilter }.ifEmpty { questions }
        } else questions
        if (totalTarget <= base.size) return base.shuffled().take(totalTarget)
        val out = mutableListOf<NcertTrapQuestion>()
        var round = 0
        while (out.size < totalTarget) {
            base.shuffled().forEach { q ->
                if (out.size < totalTarget) {
                    out += if (round == 0) q else q.copy(id = "${q.id}_r$round")
                }
            }
            round++
        }
        return out
    }
}
