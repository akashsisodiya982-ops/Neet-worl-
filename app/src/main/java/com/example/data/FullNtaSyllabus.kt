package com.example.data

data class NcertChapterItem(
    val id: String,
    val subject: NeetSubject,
    val classLevel: Int,
    val chapterNo: Int,
    val unitName: String,
    val title: String,
    val bookPart: String,
    val trapHint: String,
) {
    /** Official NCERT book code (e.g., keph1, keph2, lech2, kebo1, lebo1). */
    val ncertBookCode: String
        get() {
            val classPrefix = if (classLevel == 11) "ke" else "le"
            val subjPrefix = when (subject) {
                NeetSubject.PHYSICS -> "ph"
                NeetSubject.CHEMISTRY -> "ch"
                else -> "bo"
            }
            val partNum = if (bookPart == "Part II") "2" else "1"
            return "$classPrefix$subjPrefix$partNum"
        }

    /** Chapter index within the specific NCERT PDF volume (Part I / Part II). */
    val ncertBookChapterNo: Int
        get() = when {
            subject == NeetSubject.PHYSICS && classLevel == 11 && bookPart == "Part II" -> chapterNo - 7
            subject == NeetSubject.PHYSICS && classLevel == 12 && bookPart == "Part II" -> chapterNo - 8
            subject == NeetSubject.CHEMISTRY && classLevel == 11 && bookPart == "Part II" -> chapterNo - 6
            subject == NeetSubject.CHEMISTRY && classLevel == 12 && bookPart == "Part II" -> chapterNo - 5
            else -> chapterNo
        }

    /** Direct English medium chapter PDF download URL on the official ncert.nic.in website. */
    val directPdfUrl: String
        get() = "https://ncert.nic.in/textbook/pdf/${ncertBookCode}${ncertBookChapterNo.toString().padStart(2, '0')}.pdf"

    /** Official Hindi medium NCERT book code (e.g., khph1, khph2, lhch2, khbo1, lhbo1). */
    val hindiBookCode: String
        get() {
            val classPrefix = if (classLevel == 11) "kh" else "lh"
            val subjPrefix = when (subject) {
                NeetSubject.PHYSICS -> "ph"
                NeetSubject.CHEMISTRY -> "ch"
                else -> "bo"
            }
            val partNum = if (bookPart == "Part II") "2" else "1"
            return "$classPrefix$subjPrefix$partNum"
        }

    /** Direct Hindi medium chapter PDF download URL on the official ncert.nic.in website. */
    val directHindiPdfUrl: String
        get() = "https://ncert.nic.in/textbook/pdf/${hindiBookCode}${ncertBookChapterNo.toString().padStart(2, '0')}.pdf"
}

/**
 * Complete latest NTA / NMC NEET-UG rationalized NCERT Class 11 & 12 syllabus
 * organized chapter-wise across Physics, Chemistry, and Biology.
 * Official NCERT PDFs can be downloaded legally for free from https://ncert.nic.in/textbook.php
 * and imported per chapter into the built-in PDF Audio Reader.
 */
object FullNtaSyllabus {
    const val OFFICIAL_NCERT_URL = "https://ncert.nic.in/textbook.php"

    val allChapters: List<NcertChapterItem> = listOf(
        // ==================== PHYSICS — CLASS 11 ====================
        NcertChapterItem("p11_01", NeetSubject.PHYSICS, 11, 1, "Units & Measurements", "Units and Measurements", "Part I", "Significant figures rules during addition vs multiplication differ."),
        NcertChapterItem("p11_02", NeetSubject.PHYSICS, 11, 2, "Kinematics", "Motion in a Straight Line", "Part I", "Average speed ≠ magnitude of average velocity when direction reverses."),
        NcertChapterItem("p11_03", NeetSubject.PHYSICS, 11, 3, "Kinematics", "Motion in a Plane", "Part I", "At highest point of projectile, speed is u·cosθ (NOT zero)."),
        NcertChapterItem("p11_04", NeetSubject.PHYSICS, 11, 4, "Laws of Motion", "Laws of Motion", "Part I", "Friction opposes relative slipping tendency, NOT always motion."),
        NcertChapterItem("p11_05", NeetSubject.PHYSICS, 11, 5, "Work, Energy & Power", "Work, Energy and Power", "Part I", "Work-energy theorem holds for ALL forces (conservative + non-conservative)."),
        NcertChapterItem("p11_06", NeetSubject.PHYSICS, 11, 6, "System of Particles", "System of Particles and Rotational Motion", "Part I", "Angular momentum is conserved only when external torque is zero."),
        NcertChapterItem("p11_07", NeetSubject.PHYSICS, 11, 7, "Gravitation", "Gravitation", "Part I", "Escape velocity is independent of mass and projection angle."),
        NcertChapterItem("p11_08", NeetSubject.PHYSICS, 11, 8, "Properties of Bulk Matter", "Mechanical Properties of Solids", "Part II", "Steel has higher Young's modulus (more elastic) than rubber."),
        NcertChapterItem("p11_09", NeetSubject.PHYSICS, 11, 9, "Properties of Bulk Matter", "Mechanical Properties of Fluids", "Part II", "Bernoulli's equation applies strictly to incompressible, non-viscous streamline flow."),
        NcertChapterItem("p11_10", NeetSubject.PHYSICS, 11, 10, "Properties of Bulk Matter", "Thermal Properties of Matter", "Part II", "Anomalous expansion of water: maximum density at 4°C."),
        NcertChapterItem("p11_11", NeetSubject.PHYSICS, 11, 11, "Thermodynamics", "Thermodynamics", "Part II", "Work sign convention: +W done BY gas in Physics, opposite in Chemistry."),
        NcertChapterItem("p11_12", NeetSubject.PHYSICS, 11, 12, "Kinetic Theory", "Kinetic Theory", "Part II", "RMS speed depends on temperature in Kelvin (T), never °C."),
        NcertChapterItem("p11_13", NeetSubject.PHYSICS, 11, 13, "Oscillations & Waves", "Oscillations", "Part II", "In SHM, kinetic energy and potential energy oscillate at 2× frequency."),
        NcertChapterItem("p11_14", NeetSubject.PHYSICS, 11, 14, "Oscillations & Waves", "Waves", "Part II", "Sound speed in ideal gas is independent of pressure at constant T."),

        // ==================== PHYSICS — CLASS 12 ====================
        NcertChapterItem("p12_01", NeetSubject.PHYSICS, 12, 1, "Electrostatics", "Electric Charges and Fields", "Part I", "Zero electric flux does NOT imply zero electric field on the surface."),
        NcertChapterItem("p12_02", NeetSubject.PHYSICS, 12, 2, "Electrostatics", "Electrostatic Potential and Capacitance", "Part I", "Potential is constant inside a hollow conductor, field is zero."),
        NcertChapterItem("p12_03", NeetSubject.PHYSICS, 12, 3, "Current Electricity", "Current Electricity", "Part I", "α (temp coeff) is negative for semiconductors, positive for metals."),
        NcertChapterItem("p12_04", NeetSubject.PHYSICS, 12, 4, "Magnetism", "Moving Charges and Magnetism", "Part I", "Magnetic force does zero work on a moving charge always."),
        NcertChapterItem("p12_05", NeetSubject.PHYSICS, 12, 5, "Magnetism", "Magnetism and Matter", "Part I", "Diamagnetic susceptibility is small and negative, independent of T."),
        NcertChapterItem("p12_06", NeetSubject.PHYSICS, 12, 6, "EMI & AC", "Electromagnetic Induction", "Part I", "Induced EMF depends on rate of flux change, current also on resistance."),
        NcertChapterItem("p12_07", NeetSubject.PHYSICS, 12, 7, "EMI & AC", "Alternating Current", "Part I", "At LCR resonance, power factor is 1 and impedance equals R."),
        NcertChapterItem("p12_08", NeetSubject.PHYSICS, 12, 8, "EM Waves", "Electromagnetic Waves", "Part I", "E, B, and propagation direction form a right-handed triad: E × B."),
        NcertChapterItem("p12_09", NeetSubject.PHYSICS, 12, 9, "Optics", "Ray Optics and Optical Instruments", "Part II", "Convex lens in liquid of higher refractive index behaves as concave."),
        NcertChapterItem("p12_10", NeetSubject.PHYSICS, 12, 10, "Optics", "Wave Optics", "Part II", "Fringe width in YDSE decreases when immersed in water (λ/μ)."),
        NcertChapterItem("p12_11", NeetSubject.PHYSICS, 12, 11, "Modern Physics", "Dual Nature of Radiation and Matter", "Part II", "Stopping potential depends on frequency, NOT intensity."),
        NcertChapterItem("p12_12", NeetSubject.PHYSICS, 12, 12, "Modern Physics", "Atoms", "Part II", "Bohr model applies strictly to hydrogen-like single-electron species."),
        NcertChapterItem("p12_13", NeetSubject.PHYSICS, 12, 13, "Modern Physics", "Nuclei", "Part II", "Nuclear density is independent of mass number A (nearly constant)."),
        NcertChapterItem("p12_14", NeetSubject.PHYSICS, 12, 14, "Electronic Devices", "Semiconductor Electronics", "Part II", "Doped n-type and p-type semiconductors are electrically neutral."),

        // ==================== CHEMISTRY — CLASS 11 ====================
        NcertChapterItem("c11_01", NeetSubject.CHEMISTRY, 11, 1, "Physical", "Some Basic Concepts of Chemistry", "Part I", "Molarity changes with temperature; molality does NOT."),
        NcertChapterItem("c11_02", NeetSubject.CHEMISTRY, 11, 2, "Physical", "Structure of Atom", "Part I", "Radial nodes = n − l − 1; angular nodes = l; total = n − 1."),
        NcertChapterItem("c11_03", NeetSubject.CHEMISTRY, 11, 3, "Inorganic", "Classification of Elements and Periodicity", "Part I", "Electron gain enthalpy of Cl is more negative than F."),
        NcertChapterItem("c11_04", NeetSubject.CHEMISTRY, 11, 4, "Inorganic", "Chemical Bonding and Molecular Structure", "Part I", "B2 and O2 are paramagnetic by MOT despite even electron count."),
        NcertChapterItem("c11_05", NeetSubject.CHEMISTRY, 11, 5, "Physical", "Thermodynamics", "Part I", "Enthalpy change of ideal gas depends only on temperature."),
        NcertChapterItem("c11_06", NeetSubject.CHEMISTRY, 11, 6, "Physical", "Equilibrium", "Part I", "pH of 10⁻⁸ M HCl is ~6.98, never 8 (always include water H⁺)."),
        NcertChapterItem("c11_07", NeetSubject.CHEMISTRY, 11, 7, "Physical", "Redox Reactions", "Part II", "Check peroxides (CrO5, H2SO5) before assigning oxidation state."),
        NcertChapterItem("c11_08", NeetSubject.CHEMISTRY, 11, 8, "Organic", "Organic Chemistry: Some Basic Principles (GOC)", "Part II", "Check 1,2-hydride/methyl shift for carbocation stability."),
        NcertChapterItem("c11_09", NeetSubject.CHEMISTRY, 11, 9, "Organic", "Hydrocarbons", "Part II", "Anti-Markovnikov (Kharasch) peroxide effect works only with HBr."),

        // ==================== CHEMISTRY — CLASS 12 ====================
        NcertChapterItem("c12_01", NeetSubject.CHEMISTRY, 12, 1, "Physical", "Solutions", "Part I", "Van 't Hoff factor i > 1 for dissociation, i < 1 for association."),
        NcertChapterItem("c12_02", NeetSubject.CHEMISTRY, 12, 2, "Physical", "Electrochemistry", "Part I", "Nernst constant is 0.059/n at 298 K; check log(Q) orientation."),
        NcertChapterItem("c12_03", NeetSubject.CHEMISTRY, 12, 3, "Physical", "Chemical Kinetics", "Part I", "First-order half-life is independent of initial concentration."),
        NcertChapterItem("c12_04", NeetSubject.CHEMISTRY, 12, 4, "Inorganic", "d- and f-Block Elements", "Part I", "Zn, Cd, Hg are d-block but NOT transition elements per NCERT."),
        NcertChapterItem("c12_05", NeetSubject.CHEMISTRY, 12, 5, "Inorganic", "Coordination Compounds", "Part I", "CO and CN⁻ are strong-field ligands causing pairing in most complexes."),
        NcertChapterItem("c12_06", NeetSubject.CHEMISTRY, 12, 6, "Organic", "Haloalkanes and Haloarenes", "Part II", "SN1 gives racemic mixture; SN2 gives Walden inversion."),
        NcertChapterItem("c12_07", NeetSubject.CHEMISTRY, 12, 7, "Organic", "Alcohols, Phenols and Ethers", "Part II", "Reimer-Tiemann yields salicylaldehyde; Kolbe's yields salicylic acid."),
        NcertChapterItem("c12_08", NeetSubject.CHEMISTRY, 12, 8, "Organic", "Aldehydes, Ketones and Carboxylic Acids", "Part II", "Cannizzaro needs NO α-H; Aldol needs at least one α-H."),
        NcertChapterItem("c12_09", NeetSubject.CHEMISTRY, 12, 9, "Organic", "Amines", "Part II", "Basicity in aqueous phase: 2° > 1° > 3° for ethyl, 2° > 3° > 1°? Check Me vs Et!"),
        NcertChapterItem("c12_10", NeetSubject.CHEMISTRY, 12, 10, "Organic", "Biomolecules", "Part II", "Sucrose is a non-reducing sugar (α-D-Glc + β-D-Fru C1–C2 linkage)."),

        // ==================== BIOLOGY — CLASS 11 ====================
        NcertChapterItem("b11_01", NeetSubject.BIOLOGY, 11, 1, "Diversity in Living World", "The Living World", "Botany", "ICBN/ICZN binomial rules: genus capitalized, species lowercase, italicized."),
        NcertChapterItem("b11_02", NeetSubject.BIOLOGY, 11, 2, "Diversity in Living World", "Biological Classification", "Botany", "Viruses, viroids, prions, and lichens are NOT in Whittaker's 5 kingdoms."),
        NcertChapterItem("b11_03", NeetSubject.BIOLOGY, 11, 3, "Diversity in Living World", "Plant Kingdom", "Botany", "Rhodophyceae (red algae) have no flagellated motile stages."),
        NcertChapterItem("b11_04", NeetSubject.BIOLOGY, 11, 4, "Diversity in Living World", "Animal Kingdom", "Zoology", "Not all chordates are vertebrates; all vertebrates are chordates."),
        NcertChapterItem("b11_05", NeetSubject.BIOLOGY, 11, 5, "Structural Organisation", "Morphology of Flowering Plants", "Botany", "Potato is stem, sweet potato is root (classic analogous organ trap)."),
        NcertChapterItem("b11_06", NeetSubject.BIOLOGY, 11, 6, "Structural Organisation", "Anatomy of Flowering Plants", "Botany", "Bulliform cells in monocot (grass) leaves prevent water loss."),
        NcertChapterItem("b11_07", NeetSubject.BIOLOGY, 11, 7, "Structural Organisation", "Structural Organisation in Animals", "Zoology", "Cockroach/Frog NCERT updates: check exact chamber counts & blood flow."),
        NcertChapterItem("b11_08", NeetSubject.BIOLOGY, 11, 8, "Cell Structure", "Cell: The Unit of Life", "Botany", "Mitochondria & chloroplasts have 70S ribosomes and circular DNA."),
        NcertChapterItem("b11_09", NeetSubject.BIOLOGY, 11, 9, "Cell Structure", "Biomolecules", "Zoology", "RuBisCO is the most abundant protein in the whole biosphere."),
        NcertChapterItem("b11_10", NeetSubject.BIOLOGY, 11, 10, "Cell Structure", "Cell Cycle and Cell Division", "Botany", "S-phase doubles DNA (2C→4C); chromosome count (2n) stays unchanged."),
        NcertChapterItem("b11_11", NeetSubject.BIOLOGY, 11, 11, "Plant Physiology", "Photosynthesis in Higher Plants", "Botany", "Cyclic photophosphorylation produces ONLY ATP (no NADPH, no O2)."),
        NcertChapterItem("b11_12", NeetSubject.BIOLOGY, 11, 12, "Plant Physiology", "Respiration in Plants", "Botany", "Substrate-level phosphorylation vs oxidative phosphorylation ATP count."),
        NcertChapterItem("b11_13", NeetSubject.BIOLOGY, 11, 13, "Plant Physiology", "Plant Growth and Development", "Botany", "ABA is the stress hormone; GA promotes bolting in rosette plants."),
        NcertChapterItem("b11_14", NeetSubject.BIOLOGY, 11, 14, "Human Physiology", "Breathing and Exchange of Gases", "Zoology", "O2 dissociation curve shifts right with high CO2, H+, and temperature."),
        NcertChapterItem("b11_15", NeetSubject.BIOLOGY, 11, 15, "Human Physiology", "Body Fluids and Circulation", "Zoology", "End of T-wave marks end of ventricular systole in ECG."),
        NcertChapterItem("b11_16", NeetSubject.BIOLOGY, 11, 16, "Human Physiology", "Excretory Products and their Elimination", "Zoology", "Henle's loop descending limb is permeable to water, NOT electrolytes."),
        NcertChapterItem("b11_17", NeetSubject.BIOLOGY, 11, 17, "Human Physiology", "Locomotion and Movement", "Zoology", "During muscle contraction, A-band stays constant; I-band and H-zone shorten."),
        NcertChapterItem("b11_18", NeetSubject.BIOLOGY, 11, 18, "Human Physiology", "Neural Control and Coordination", "Zoology", "Na+/K+ pump moves 3 Na+ out and 2 K+ in using ATP."),
        NcertChapterItem("b11_19", NeetSubject.BIOLOGY, 11, 19, "Human Physiology", "Chemical Coordination and Integration", "Zoology", "Oxytocin & vasopressin are synthesized in hypothalamus, released by post-pituitary."),

        // ==================== BIOLOGY — CLASS 12 ====================
        NcertChapterItem("b12_01", NeetSubject.BIOLOGY, 12, 1, "Reproduction", "Sexual Reproduction in Flowering Plants", "Botany", "Endosperm in angiosperms is usually triploid (3n) by triple fusion."),
        NcertChapterItem("b12_02", NeetSubject.BIOLOGY, 12, 2, "Reproduction", "Human Reproduction", "Zoology", "Secondary oocyte finishes Meiosis II only when sperm enters."),
        NcertChapterItem("b12_03", NeetSubject.BIOLOGY, 12, 3, "Reproduction", "Reproductive Health", "Zoology", "Copper IUDs suppress sperm motility and fertilizing capacity."),
        NcertChapterItem("b12_04", NeetSubject.BIOLOGY, 12, 4, "Genetics & Evolution", "Principles of Inheritance and Variation", "Botany", "Incomplete dominance gives 1:2:1 both phenotypic and genotypic ratios."),
        NcertChapterItem("b12_05", NeetSubject.BIOLOGY, 12, 5, "Genetics & Evolution", "Molecular Basis of Inheritance", "Botany", "Template strand is 3'→5'; mRNA sequence matches coding strand (U for T)."),
        NcertChapterItem("b12_06", NeetSubject.BIOLOGY, 12, 6, "Genetics & Evolution", "Evolution", "Zoology", "Hardy-Weinberg equilibrium is broken by gene flow, drift, mutation, selection."),
        NcertChapterItem("b12_07", NeetSubject.BIOLOGY, 12, 7, "Biology & Human Welfare", "Human Health and Disease", "Zoology", "Plasmodium sporozoite is the infective form for humans."),
        NcertChapterItem("b12_08", NeetSubject.BIOLOGY, 12, 8, "Biology & Human Welfare", "Microbes in Human Welfare", "Botany", "Cyclosporin-A (immunosuppressant) from Trichoderma polysporum."),
        NcertChapterItem("b12_09", NeetSubject.BIOLOGY, 12, 9, "Biotechnology", "Biotechnology: Principles and Processes", "Botany", "BamHI site sits in TetR gene of pBR322, NOT AmpR."),
        NcertChapterItem("b12_10", NeetSubject.BIOLOGY, 12, 10, "Biotechnology", "Biotechnology and its Applications", "Botany", "Cry IAc & IIAb control cotton bollworms; Cry IAb controls corn borer."),
        NcertChapterItem("b12_11", NeetSubject.BIOLOGY, 12, 11, "Ecology", "Organisms and Populations", "Botany", "Commensalism (+, 0) vs Amensalism (−, 0) vs Mutualism (+, +)."),
        NcertChapterItem("b12_12", NeetSubject.BIOLOGY, 12, 12, "Ecology", "Ecosystem", "Botany", "Pyramid of energy is ALWAYS upright; biomass in sea is inverted."),
        NcertChapterItem("b12_13", NeetSubject.BIOLOGY, 12, 13, "Ecology", "Biodiversity and Conservation", "Botany", "In-situ (national parks, hotspots) vs ex-situ (seed banks, cryo)."),
    )

    fun byFilter(subject: NeetSubject, classLevel: Int): List<NcertChapterItem> =
        allChapters.filter {
            (subject == NeetSubject.GENERAL || it.subject == subject) &&
                (classLevel == 0 || it.classLevel == classLevel)
        }
}
