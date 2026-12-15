package com.example.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

data class DailyQuizQuestion(
    val id: String,
    val topic: String,
    val subTopic: String,
    val difficulty: String, // EASY, MEDIUM, HARD
    val questionText: String,
    val options: List<String>,
    val correctIndex: Int,
    val hint: String,
    val explanation: String,
    val isAiGenerated: Boolean = false
)

data class DailyQuizStats(
    val lastSolvedDateKey: String = "",
    val todayDateKey: String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()),
    val todayAnswered: Int = 0,
    val todayCorrect: Int = 0,
    val dailyStreak: Int = 0,
    val totalSolved: Int = 0
) {
    val todayAccuracyPercent: Int
        get() = if (todayAnswered > 0) ((todayCorrect * 100.0) / todayAnswered).toInt().coerceIn(0, 100) else 0
}

object DailyQuizBank {
    fun todayDateKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun todayPrettyLabel(): String = SimpleDateFormat("EEE, dd MMM", Locale.US).format(Date())

    /**
     * Deterministically orders today's curated competitive exam questions based on calendar date
     * so aspirants receive a fresh daily sequence every morning, while keeping all topics available
     * for instant topic-wise filtering.
     */
    fun getTodaysQuestions(dateKey: String = todayDateKey()): List<DailyQuizQuestion> {
        val seed = dateKey.hashCode().toLong()
        return curatedQuestions.shuffled(Random(seed))
    }

    private val curatedQuestions: List<DailyQuizQuestion> = listOf(
        // --- INDIAN POLITY ---
        DailyQuizQuestion(
            id = "dq_pol_1",
            topic = "Polity",
            subTopic = "Fundamental Rights",
            difficulty = "EASY",
            questionText = "Which Article of the Indian Constitution empowers the Supreme Court to issue writs for the enforcement of Fundamental Rights?",
            options = listOf(
                "Article 19",
                "Article 32",
                "Article 226",
                "Article 136"
            ),
            correctIndex = 1,
            hint = "Dr. B. R. Ambedkar called this provision the 'heart and soul' of the Constitution; Article 226 belongs to High Courts.",
            explanation = "Article 32 grants the right to constitutional remedies and empowers the Supreme Court to issue Habeas Corpus, Mandamus, Prohibition, Quo Warranto, and Certiorari writs."
        ),
        DailyQuizQuestion(
            id = "dq_pol_2",
            topic = "Polity",
            subTopic = "Parliament & Money Bills",
            difficulty = "MEDIUM",
            questionText = "Who has the final authority to decide whether a Bill introduced in Parliament is a Money Bill?",
            options = listOf(
                "President of India",
                "Finance Minister",
                "Speaker of the Lok Sabha",
                "Chairman of the Rajya Sabha"
            ),
            correctIndex = 2,
            hint = "Money Bills can only be introduced in the Lower House, and its presiding officer certifies them under Article 110(3).",
            explanation = "Under Article 110(3), if any question arises whether a Bill is a Money Bill or not, the decision of the Speaker of the House of the People (Lok Sabha) is final."
        ),
        DailyQuizQuestion(
            id = "dq_pol_3",
            topic = "Polity",
            subTopic = "Constitutional Amendments",
            difficulty = "HARD",
            questionText = "The 'Basic Structure Doctrine' restricting Parliament's amending power under Article 368 was propounded in which landmark judgment?",
            options = listOf(
                "Golaknath v. State of Punjab (1967)",
                "Kesavananda Bharati v. State of Kerala (1973)",
                "Minerva Mills v. Union of India (1980)",
                "S. R. Bommai v. Union of India (1994)"
            ),
            correctIndex = 1,
            hint = "This historic 13-judge bench verdict was delivered in 1973 by a narrow 7–6 majority.",
            explanation = "In Kesavananda Bharati v. State of Kerala (1973), the Supreme Court held that Parliament can amend any part of the Constitution except its 'Basic Structure'."
        ),

        // --- INDIAN ECONOMY ---
        DailyQuizQuestion(
            id = "dq_eco_1",
            topic = "Economy",
            subTopic = "Monetary Policy",
            difficulty = "EASY",
            questionText = "When the Reserve Bank of India (RBI) increases the Repo Rate, what is the immediate intended effect on the economy?",
            options = listOf(
                "Increase money supply and stimulate inflation",
                "Make commercial borrowing costlier to curb inflation",
                "Reduce statutory liquidity requirements for banks",
                "Depreciate the domestic currency immediately"
            ),
            correctIndex = 1,
            hint = "Repo Rate is the rate at which commercial banks borrow short-term funds from the RBI; higher rates tighten liquidity.",
            explanation = "A Repo Rate hike raises borrowing costs for banks, which slows credit growth and aggregate demand, helping contain inflation."
        ),
        DailyQuizQuestion(
            id = "dq_eco_2",
            topic = "Economy",
            subTopic = "Fiscal Policy",
            difficulty = "MEDIUM",
            questionText = "Primary Deficit in the Union Budget is mathematically equal to:",
            options = listOf(
                "Revenue Deficit minus Capital Expenditure",
                "Fiscal Deficit minus Interest Payments",
                "Total Expenditure minus Total Receipts",
                "Fiscal Deficit plus Grants for Creation of Capital Assets"
            ),
            correctIndex = 1,
            hint = "Think of Primary Deficit as current-year borrowing needs excluding the burden of servicing past debt.",
            explanation = "Primary Deficit = Fiscal Deficit − Interest Payments. It indicates how much government borrowing is going toward expenses other than interest on previous loans."
        ),
        DailyQuizQuestion(
            id = "dq_eco_3",
            topic = "Economy",
            subTopic = "External Sector",
            difficulty = "HARD",
            questionText = "Which of the following is recorded under the Current Account of India's Balance of Payments (BoP)?",
            options = listOf(
                "Foreign Direct Investment (FDI) inflows",
                "External Commercial Borrowings (ECB)",
                "Remittances sent home by Indian workers abroad",
                "Foreign Portfolio Investment (FPI) in equities"
            ),
            correctIndex = 2,
            hint = "Capital Account tracks changes in ownership of assets/liabilities; look for unrequited 'invisible' transfers.",
            explanation = "Private remittances are unilateral current transfers recorded under 'Invisibles' in the Current Account, whereas FDI, FPI, and ECB belong to the Capital Account."
        ),

        // --- MODERN HISTORY ---
        DailyQuizQuestion(
            id = "dq_his_1",
            topic = "History",
            subTopic = "National Movement",
            difficulty = "EASY",
            questionText = "Which Indian National Congress session of 1929 adopted the historic resolution of 'Purna Swaraj' (Complete Independence)?",
            options = listOf(
                "Calcutta Session",
                "Lahore Session",
                "Karachi Session",
                "Lucknow Session"
            ),
            correctIndex = 1,
            hint = "Presided over by Jawaharlal Nehru on the banks of the Ravi river in December 1929.",
            explanation = "At the Lahore Session (December 1929) presided over by Jawaharlal Nehru, the INC declared Purna Swaraj as its goal and fixed 26 January 1930 as Independence Day."
        ),
        DailyQuizQuestion(
            id = "dq_his_2",
            topic = "History",
            subTopic = "British Reforms",
            difficulty = "MEDIUM",
            questionText = "The 'Diarchy' system in British Indian provinces was first introduced by which legislative Act?",
            options = listOf(
                "Indian Councils Act, 1909",
                "Government of India Act, 1919",
                "Government of India Act, 1935",
                "Indian Independence Act, 1947"
            ),
            correctIndex = 1,
            hint = "Also known as the Montagu–Chelmsford Reforms, it split provincial subjects into 'Reserved' and 'Transferred' lists.",
            explanation = "The Government of India Act, 1919 introduced provincial diarchy; the 1935 Act later abolished provincial diarchy and proposed it at the Centre."
        ),
        DailyQuizQuestion(
            id = "dq_his_3",
            topic = "History",
            subTopic = "Socio-Religious Reforms",
            difficulty = "MEDIUM",
            questionText = "Who founded the 'Satyashodhak Samaj' (Truth-Seekers' Society) in Maharashtra in 1873?",
            options = listOf(
                "Swami Dayananda Saraswati",
                "Jyotirao Phule",
                "Mahadev Govind Ranade",
                "Raja Ram Mohan Roy"
            ),
            correctIndex = 1,
            hint = "He also authored 'Gulamgiri' and pioneered girls' education in Pune alongside Savitribai Phule.",
            explanation = "Mahatma Jyotirao Phule established the Satyashodhak Samaj in Pune in 1873 to champion social equality and education for marginalized communities."
        ),

        // --- GEOGRAPHY & ENVIRONMENT ---
        DailyQuizQuestion(
            id = "dq_geo_1",
            topic = "Geography",
            subTopic = "Indian Rivers",
            difficulty = "EASY",
            questionText = "Which major peninsular river of India flows westward through a rift valley into the Arabian Sea?",
            options = listOf(
                "Godavari",
                "Krishna",
                "Narmada",
                "Kaveri"
            ),
            correctIndex = 2,
            hint = "It rises from the Amarkantak Plateau and flows between the Vindhya and Satpura ranges.",
            explanation = "The Narmada (along with Tapi) flows westward through a structural rift valley between the Vindhya and Satpura ranges and forms an estuary at the Gulf of Khambhat."
        ),
        DailyQuizQuestion(
            id = "dq_geo_2",
            topic = "Geography",
            subTopic = "Climate & Environment",
            difficulty = "MEDIUM",
            questionText = "The Ramsar Convention, an international treaty adopted in 1971, is primarily dedicated to the conservation of:",
            options = listOf(
                "Migratory desert fauna",
                "Wetlands of international importance",
                "Stratospheric ozone-depleting substances",
                "Deep-sea hydrothermal vents"
            ),
            correctIndex = 1,
            hint = "Think of Chilika Lake, Keoladeo National Park, and Loktak Lake—ecosystems bridging land and water.",
            explanation = "Signed in Ramsar, Iran (1971), the Ramsar Convention provides the framework for conservation and wise use of wetlands and their resources."
        ),
        DailyQuizQuestion(
            id = "dq_geo_3",
            topic = "Geography",
            subTopic = "Oceanography",
            difficulty = "HARD",
            questionText = "During a strong El Niño event in the Pacific Ocean, what is the typical impact on the Indian Southwest Monsoon?",
            options = listOf(
                "Unusually abundant rainfall across western India",
                "Weakening of monsoon winds and below-normal rainfall",
                "Complete reversal of trade winds in the Atlantic",
                "Rapid cooling of the eastern equatorial Pacific"
            ),
            correctIndex = 1,
            hint = "El Niño warms the eastern/central Pacific, shifting convective rainfall away from the western Pacific and Indian Ocean.",
            explanation = "Abnormal warming of the central/eastern Pacific weakens the Walker Circulation and often suppresses Indian Southwest Monsoon rainfall, increasing drought risk."
        ),

        // --- QUANTITATIVE APTITUDE ---
        DailyQuizQuestion(
            id = "dq_qnt_1",
            topic = "Quant",
            subTopic = "Percentages",
            difficulty = "EASY",
            questionText = "If the price of a study tablet increases by 25%, by what percentage must a student reduce consumption of accessories (or quantity) to keep total expenditure unchanged?",
            options = listOf(
                "16.67%",
                "20%",
                "25%",
                "33.33%"
            ),
            correctIndex = 1,
            hint = "Use the ratio shortcut: +25% is +1/4 (4 → 5), so the reverse reduction from 5 back to 4 is 1/5.",
            explanation = "When price rises by r/(100) = 1/4, quantity must drop by 1/(4+1) = 1/5 = 20% to keep Price × Quantity constant."
        ),
        DailyQuizQuestion(
            id = "dq_qnt_2",
            topic = "Quant",
            subTopic = "Time & Work",
            difficulty = "MEDIUM",
            questionText = "Pipe A can fill a tank in 12 hours and Pipe B can fill it in 18 hours. If both pipes are opened together, how long will they take to fill the tank?",
            options = listOf(
                "6 hours 30 minutes",
                "7 hours 12 minutes",
                "7 hours 30 minutes",
                "8 hours"
            ),
            correctIndex = 1,
            hint = "Take LCM(12, 18) = 36 units of tank capacity. Find their combined hourly rate (3 + 2 = 5 units/hr).",
            explanation = "Combined rate = 36 / (3 + 2) = 36/5 = 7.2 hours. Since 0.2 × 60 = 12 minutes, the tank fills in 7 hours 12 minutes."
        ),
        DailyQuizQuestion(
            id = "dq_qnt_3",
            topic = "Quant",
            subTopic = "Compound Interest",
            difficulty = "HARD",
            questionText = "A sum of money placed at compound interest doubles itself in 5 years. In how many years will it become 8 times itself at the same rate?",
            options = listOf(
                "10 years",
                "12 years",
                "15 years",
                "20 years"
            ),
            correctIndex = 2,
            hint = "In compound interest, equal time periods multiply the amount by the same factor. Express 8 as a power of 2.",
            explanation = "Since 8 = 2³, the money must double 3 times. Each doubling takes 5 years, so total time = 3 × 5 = 15 years."
        ),

        // --- LOGICAL REASONING ---
        DailyQuizQuestion(
            id = "dq_rsn_1",
            topic = "Reasoning",
            subTopic = "Number Series",
            difficulty = "EASY",
            questionText = "Find the next term in the series: 3, 7, 15, 31, 63, ?",
            options = listOf(
                "95",
                "125",
                "127",
                "131"
            ),
            correctIndex = 2,
            hint = "Compare each term with powers of 2 (4, 8, 16, 32, 64...) or try doubling and adding 1.",
            explanation = "Each term follows the rule (previous × 2) + 1, or equivalently 2ⁿ − 1. Thus 63 × 2 + 1 = 127."
        ),
        DailyQuizQuestion(
            id = "dq_rsn_2",
            topic = "Reasoning",
            subTopic = "Syllogisms",
            difficulty = "MEDIUM",
            questionText = "Statements: All engineers are analysts. Some analysts are poets.\nConclusions:\nI. Some poets are engineers.\nII. Some analysts are engineers.",
            options = listOf(
                "Only Conclusion I follows",
                "Only Conclusion II follows",
                "Both I and II follow",
                "Neither I nor II follows"
            ),
            correctIndex = 1,
            hint = "Draw a Venn diagram where 'Engineers' sits inside 'Analysts', and 'Poets' overlaps 'Analysts' without necessarily touching 'Engineers'.",
            explanation = "'All engineers are analysts' guarantees 'Some analysts are engineers' (II follows). However, poets need not overlap engineers, so I is only a possibility, not definite."
        ),
        DailyQuizQuestion(
            id = "dq_rsn_3",
            topic = "Reasoning",
            subTopic = "Coding-Decoding",
            difficulty = "MEDIUM",
            questionText = "If in a certain code, 'EXAM' is written as 'GZCO', how is 'TEST' coded in the same language?",
            options = listOf(
                "VGUV",
                "UFUT",
                "VGVU",
                "WGVW"
            ),
            correctIndex = 0,
            hint = "Check the alphabetical shift between E→G, X→Z, A→C, M→O. Every letter advances by the same constant offset.",
            explanation = "Each letter shifts forward by +2 positions: T(+2)=V, E(+2)=G, S(+2)=U, T(+2)=V → VGUV."
        ),

        // --- GENERAL SCIENCE ---
        DailyQuizQuestion(
            id = "dq_sci_1",
            topic = "Science",
            subTopic = "Biology",
            difficulty = "EASY",
            questionText = "Which cell organelle is responsible for synthesizing ATP through aerobic respiration and contains its own circular DNA?",
            options = listOf(
                "Golgi Apparatus",
                "Mitochondria",
                "Lysosome",
                "Smooth Endoplasmic Reticulum"
            ),
            correctIndex = 1,
            hint = "Known as the 'powerhouse of the cell', it is semi-autonomous because it carries its own genome and ribosomes.",
            explanation = "Mitochondria generate most of the cell's ATP via oxidative phosphorylation and possess their own double membrane and circular mitochondrial DNA."
        ),
        DailyQuizQuestion(
            id = "dq_sci_2",
            topic = "Science",
            subTopic = "Physics",
            difficulty = "MEDIUM",
            questionText = "Optical fibers used in high-speed internet transmission operate primarily on which physical phenomenon?",
            options = listOf(
                "Diffraction of light",
                "Total Internal Reflection",
                "Polarization of light",
                "Photoelectric effect"
            ),
            correctIndex = 1,
            hint = "Light travels inside a denser glass core surrounded by lower-refractive-index cladding at angles exceeding the critical angle.",
            explanation = "Total Internal Reflection (TIR) keeps light signals trapped inside the fiber core with minimal attenuation over long distances."
        ),
        DailyQuizQuestion(
            id = "dq_sci_3",
            topic = "Science",
            subTopic = "Chemistry",
            difficulty = "MEDIUM",
            questionText = "Which gas is mainly responsible for the sharp, pungent smell near photocopiers and protects Earth from UV-B radiation in the stratosphere?",
            options = listOf(
                "Nitrous Oxide (N₂O)",
                "Ozone (O₃)",
                "Methane (CH₄)",
                "Sulfur Dioxide (SO₂)"
            ),
            correctIndex = 1,
            hint = "It is a triatomic allotrope of oxygen formed by electrical discharges or UV photolysis.",
            explanation = "Ozone (O₃) absorbs harmful ultraviolet radiation in the stratosphere and is also produced in trace amounts by high-voltage sparks in photocopiers."
        ),

        // --- COMPUTER & CS (GATE / SSC / BANKING) ---
        DailyQuizQuestion(
            id = "dq_cs_1",
            topic = "CS & Tech",
            subTopic = "Algorithms",
            difficulty = "EASY",
            questionText = "What is the worst-case time complexity of searching for an element in a sorted array of size n using Binary Search?",
            options = listOf(
                "O(1)",
                "O(log n)",
                "O(n)",
                "O(n log n)"
            ),
            correctIndex = 1,
            hint = "Each comparison cuts the remaining search interval in half.",
            explanation = "Because the search range halves on every iteration (n → n/2 → n/4 ... → 1), Binary Search completes in at most ⌊log₂ n⌋ + 1 comparisons, i.e., O(log n)."
        ),
        DailyQuizQuestion(
            id = "dq_cs_2",
            topic = "CS & Tech",
            subTopic = "Operating Systems",
            difficulty = "MEDIUM",
            questionText = "Which of the following is NOT one of Coffman's four necessary conditions for a Deadlock to occur in an Operating System?",
            options = listOf(
                "Mutual Exclusion",
                "Hold and Wait",
                "Preemption Allowed",
                "Circular Wait"
            ),
            correctIndex = 2,
            hint = "Deadlocks require resources to be locked up without the OS forcibly taking them back.",
            explanation = "The four Coffman conditions are Mutual Exclusion, Hold and Wait, No Preemption, and Circular Wait. Allowing preemption actually prevents deadlock."
        ),
        DailyQuizQuestion(
            id = "dq_cs_3",
            topic = "CS & Tech",
            subTopic = "DBMS",
            difficulty = "HARD",
            questionText = "In relational databases, a table is in Boyce–Codd Normal Form (BCNF) if and only if for every non-trivial functional dependency X → Y:",
            options = listOf(
                "Y is a prime attribute",
                "X is a superkey of the relation",
                "X has no composite columns",
                "Y contains no NULL values"
            ),
            correctIndex = 1,
            hint = "BCNF is a stricter version of 3NF that removes the exception allowing Y to merely be a prime attribute.",
            explanation = "BCNF requires the determinant (left-hand side X) of every non-trivial functional dependency X → Y to be a superkey, eliminating redundancy from overlapping candidate keys."
        )
    )
}
