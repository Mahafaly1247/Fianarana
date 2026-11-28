package com.example.ai

import com.example.data.NoteEntity
import com.example.data.QuizQuestion
import java.text.Normalizer

data class OfflineAnswer(
    val text: String,
    val matchedTopic: String? = null,
)

object OfflineTutorEngine {

    private data class CurriculumTopic(
        val title: String,
        val subject: String,
        val keywords: List<String>,
        val summary: String,
        val simpleExplanation: String,
        val cards: List<Pair<String, String>>,
        val quiz: List<QuizQuestion>,
    )

    private val curriculumTopics = listOf(
        CurriculumTopic(
            title = "Théorème de Pythagore",
            subject = "Maths",
            keywords = listOf("pythagore", "triangle rectangle", "hypotenuse", "bc2", "ab2", "ac2", "reciproque"),
            summary = "• S'applique uniquement dans un triangle rectangle.\n• Formule : BC² = AB² + AC² si ABC est rectangle en A.\n• L'hypoténuse est le côté opposé à l'angle droit (le plus long).\n• Réciproque : si BC² = AB² + AC², le triangle est rectangle en A.\n• Exemple classique : 3 cm, 4 cm, 5 cm (9 + 16 = 25).",
            simpleExplanation = "Imagine un coin d'équerre (un angle droit de 90°). Le grand côté en face s'appelle l'hypoténuse. Si tu construis un carré sur chaque côté, la surface du grand carré est exactement égale à la somme des deux autres carrés.\n\nExemple pratique : pour vérifier qu'un mur ou un terrain de foot forme bien un angle droit à Madagascar, les maçons utilisent souvent la règle 3-4-5 (3² + 4² = 5²).",
            cards = listOf(
                "Que dit le théorème de Pythagore ?" to "Dans un triangle rectangle, le carré de l'hypoténuse est égal à la somme des carrés des deux autres côtés.",
                "Comment repérer l'hypoténuse ?" to "C'est le côté opposé à l'angle droit et toujours le plus long côté.",
                "Si AB = 6 cm et AC = 8 cm (rectangle en A), que vaut BC ?" to "BC² = 36 + 64 = 100, donc BC = 10 cm.",
                "À quoi sert la réciproque de Pythagore ?" to "À démontrer qu'un triangle est rectangle à partir des longueurs de ses trois côtés."
            ),
            quiz = listOf(
                QuizQuestion(
                    "Dans un triangle ABC rectangle en A, quelle égalité est vraie ?",
                    listOf("BC² = AB² + AC²", "AB² = BC² + AC²", "BC = AB + AC", "BC² = AB² − AC²"),
                    0,
                    "L'hypoténuse BC est opposée à l'angle droit : son carré vaut la somme des carrés des deux autres côtés."
                ),
                QuizQuestion(
                    "Un triangle a des côtés de 6 cm, 8 cm et 10 cm. Est-il rectangle ?",
                    listOf("Oui, car 10² = 6² + 8²", "Non, car 6 + 8 ≠ 10", "Oui, car 6 × 8 = 48", "Non, car 10² ≠ 6 + 8"),
                    0,
                    "100 = 36 + 64 : d'après la réciproque de Pythagore, le triangle est bien rectangle."
                ),
                QuizQuestion(
                    "Dans un triangle rectangle, quel est le plus long côté ?",
                    listOf("L'hypoténuse", "Le plus petit côté adjacent", "La médiane", "Cela dépend du triangle"),
                    0,
                    "L'hypoténuse, opposée à l'angle droit, est toujours le plus long côté."
                )
            )
        ),
        CurriculumTopic(
            title = "Théorème de Thalès & Fractions",
            subject = "Maths",
            keywords = listOf("thales", "parallele", "proportion", "fraction", "denominateur", "numerateur", "equation"),
            summary = "• Thalès : deux droites sécantes coupées par deux parallèles donnent des longueurs proportionnelles (AM/AB = AN/AC = MN/BC).\n• Réciproque de Thalès : sert à prouver que deux droites sont parallèles.\n• Fractions : pour additionner ou soustraire, on met au même dénominateur.\n• Multiplication : (a/b) × (c/d) = (a×c)/(b×d). Division : multiplier par l'inverse.\n• Équation du 1er degré : isoler l'inconnue x en gardant l'égalité équilibrée.",
            simpleExplanation = "Le théorème de Thalès sert à calculer une longueur inaccessible grâce à l'ombre ou à un agrandissement/réduction de triangle.\n\nPour les fractions, pense à couper un mofo gasy en parts égales : le dénominateur (en bas) dit en combien de parts on coupe, le numérateur (en haut) dit combien de parts on prend.",
            cards = listOf(
                "Quelle condition faut-il pour appliquer Thalès ?" to "Deux droites parallèles qui coupent deux droites sécantes.",
                "Comment additionner deux fractions a/b + c/d ?" to "On les met d'abord au même dénominateur avant d'additionner les numérateurs.",
                "Comment diviser par une fraction c/d ?" to "On multiplie par son inverse d/c."
            ),
            quiz = listOf(
                QuizQuestion(
                    "Que donne 1/2 + 1/3 ?",
                    listOf("5/6", "2/5", "1/5", "2/6"),
                    0,
                    "Au même dénominateur 6 : 3/6 + 2/6 = 5/6."
                ),
                QuizQuestion(
                    "À quoi sert la réciproque du théorème de Thalès ?",
                    listOf("À prouver que deux droites sont parallèles", "À prouver qu'un triangle est rectangle", "À calculer une aire", "À résoudre une inéquation"),
                    0,
                    "Si les rapports de longueurs sont égaux et les points alignés dans le même ordre, alors les droites sont parallèles."
                )
            )
        ),
        CurriculumTopic(
            title = "La photosynthèse",
            subject = "SVT",
            keywords = listOf("photosynthese", "chloroplaste", "chlorophylle", "glucose", "stomate", "plante", "co2", "svt"),
            summary = "• Fabrication de matière organique (glucose) par les plantes vertes.\n• Se déroule dans les chloroplastes grâce à la chlorophylle.\n• Réactifs : eau (H₂O), sels minéraux, CO₂ et énergie lumineuse.\n• Équation : 6 CO₂ + 6 H₂O + lumière → C₆H₁₂O₆ + 6 O₂.\n• Le dioxygène (O₂) est rejeté par les stomates des feuilles.",
            simpleExplanation = "La plante vert prépare sa propre nourriture comme une petite cuisine solaire : les racines boivent l'eau du sol, les feuilles respirent le CO₂ de l'air par de minuscules bouches (les stomates), et la lumière du soleil permet à la chlorophylle de fabriquer du sucre (glucose) tout en libérant de l'oxygène pour nous.",
            cards = listOf(
                "Où se déroule la photosynthèse dans la cellule végétale ?" to "Dans les chloroplastes, grâce à la chlorophylle.",
                "Par où entre le CO₂ dans la feuille ?" to "Par les stomates.",
                "Quel gaz est rejeté lors de la photosynthèse ?" to "Le dioxygène (O₂)."
            ),
            quiz = listOf(
                QuizQuestion(
                    "Quel pigment capte l'énergie lumineuse lors de la photosynthèse ?",
                    listOf("La chlorophylle", "L'hémoglobine", "L'amidon", "Le glucose"),
                    0,
                    "La chlorophylle, située dans les chloroplastes, donne la couleur verte et capte la lumière."
                ),
                QuizQuestion(
                    "Quels sont les produits de la photosynthèse ?",
                    listOf("Glucose et dioxygène (O₂)", "CO₂ et eau", "Sels minéraux et azote", "Uniquement de l'eau"),
                    0,
                    "La plante produit de la matière organique (glucose) et rejette du dioxygène."
                )
            )
        ),
        CurriculumTopic(
            title = "Indépendance de Madagascar & Histoire",
            subject = "Histoire-Géo",
            keywords = listOf("independance", "madagascar", "1960", "1947", "1958", "tsiranana", "colonie", "26 juin", "29 mars", "histoire"),
            summary = "• 1896 : Madagascar devient colonie française.\n• 29 mars 1947 : grand soulèvement nationaliste (MDRM), durement réprimé.\n• 1956 : loi-cadre Defferre préparant l'autonomie.\n• 14 octobre 1958 : proclamation de la Première République malgache.\n• 26 juin 1960 : proclamation officielle de l'indépendance, Philibert Tsiranana 1er président.",
            simpleExplanation = "Pour retenir les 4 dates clés du parcours vers l'indépendance de Madagascar :\n1896 (colonisation) → 29 mars 1947 (insurrection) → 14 octobre 1958 (République) → 26 juin 1960 (Indépendance, fête nationale).",
            cards = listOf(
                "Quelle est la date exacte de l'indépendance de Madagascar ?" to "Le 26 juin 1960.",
                "Que commémore-t-on le 29 mars à Madagascar ?" to "Le soulèvement nationaliste du 29 mars 1947.",
                "Qui fut le premier président de la République malgache ?" to "Philibert Tsiranana."
            ),
            quiz = listOf(
                QuizQuestion(
                    "Quand a été proclamée la République malgache avant l'indépendance ?",
                    listOf("Le 14 octobre 1958", "Le 26 juin 1960", "Le 29 mars 1947", "Le 6 août 1896"),
                    0,
                    "La République malgache a été proclamée le 14 octobre 1958, suivie de l'indépendance le 26 juin 1960."
                ),
                QuizQuestion(
                    "Qui est devenu le premier président de la République de Madagascar ?",
                    listOf("Philibert Tsiranana", "Didier Ratsiraka", "Andry Rajoelina", "Jean Ralaimongo"),
                    0,
                    "Philibert Tsiranana a été élu premier président de la Première République."
                )
            )
        ),
        CurriculumTopic(
            title = "Loi d'Ohm, Poids & Masse",
            subject = "Physique-Chimie",
            keywords = listOf("ohm", "tension", "intensite", "resistance", "poids", "masse", "newton", "physique", "u=ri", "p=mg"),
            summary = "• Loi d'Ohm : U = R × I (U en volts V, R en ohms Ω, I en ampères A).\n• Poids d'un corps : P = m × g (P en newtons N, m en kg, g ≈ 9,8 N/kg).\n• La masse m reste constante partout ; le poids P varie selon l'astre.\n• Puissance électrique : P = U × I (en watts W).\n• Énergie électrique : E = P × t (en joules J ou wattheures Wh).",
            simpleExplanation = "Pour la loi d'Ohm (U = R × I) : imagine l'eau dans un tuyau. La tension U est la pression, l'intensité I est le débit, et la résistance R est un rétrécissement qui freine le passage.\n\nAttention au piège d'examen : sur la balance on mesure la masse en kg, alors que le poids en newtons se mesure avec un dynamomètre.",
            cards = listOf(
                "Quelle est la formule de la loi d'Ohm et ses unités ?" to "U = R × I, avec U en volts (V), R en ohms (Ω) et I en ampères (A).",
                "Quelle est la différence entre poids et masse ?" to "La masse (en kg) est constante ; le poids (en N, P = m × g) dépend de la pesanteur.",
                "Comment calcule-t-on la puissance électrique ?" to "P = U × I (en watts)."
            ),
            quiz = listOf(
                QuizQuestion(
                    "Si R = 10 Ω et I = 2 A, quelle est la tension U ?",
                    listOf("20 V", "5 V", "12 V", "0,2 V"),
                    0,
                    "D'après la loi d'Ohm : U = R × I = 10 × 2 = 20 V."
                ),
                QuizQuestion(
                    "Avec quelle unité mesure-t-on le poids ?",
                    listOf("Le newton (N)", "Le kilogramme (kg)", "Le joule (J)", "Le watt (W)"),
                    0,
                    "Le poids est une force : il s'exprime en newtons (N)."
                )
            )
        ),
        CurriculumTopic(
            title = "Méthode de révision & Examens (CEPE, BEPC, Bac)",
            subject = "Français",
            keywords = listOf("plan", "revision", "bepc", "cepe", "bac", "baccalaureat", "retenir", "memoire", "methode", "organiser"),
            summary = "• Réviser par blocs courts de 25 à 40 minutes avec 5 minutes de pause.\n• Rappel actif : fermer la fiche et réciter ou faire des cartes mémoire.\n• Espacer les séances (J+1, J+3, J+7) plutôt que tout relire la veille.\n• S'entraîner sur des annales chronométrées pour les matières à fort coefficient.\n• Dormir suffisamment : la mémoire consolide les leçons pendant le sommeil.",
            simpleExplanation = "Voici un plan de révision simple pour le CEPE, BEPC ou Baccalauréat :\n1. Chaque soir : 1 fiche courte (15 min) + 1 paquet de cartes mémoire (10 min).\n2. Deux fois par semaine : un quiz ou un exercice type examen sans regarder le cours.\n3. Note tes points faibles dans l'Agenda pour les revoir 3 jours plus tard.",
            cards = listOf(
                "Qu'est-ce que le rappel actif ?" to "Tester sa mémoire sans regarder le cours (cartes mémoire, quiz, récitation) au lieu de relire passivement.",
                "Pourquoi espacer ses révisions ?" to "Pour ancrer les connaissances dans la mémoire à long terme."
            ),
            quiz = listOf(
                QuizQuestion(
                    "Quelle technique aide le plus à retenir une leçon durablement ?",
                    listOf("Se tester avec des cartes mémoire et des quiz", "Relire dix fois la même page la veille", "Copier le cours sans réfléchir", "Réviser 5 heures sans pause"),
                    0,
                    "Le rappel actif (se tester sans regarder la réponse) renforce fortement la mémorisation."
                )
            )
        ),
        CurriculumTopic(
            title = "Malagasy — Ohabolana & Fitsipi-pitenenana",
            subject = "Malagasy",
            keywords = listOf("malagasy", "ohabolana", "kabary", "fitsipika", "matoanteny", "mpamari-toetra", "fiteny"),
            summary = "• Ny ohabolana dia teny fohy mirakitra fahendrena malagasy.\n• Ohatra : « Ny firaisan-kina no hery », « Izay mitambatra vato, izay misaraka fasika ».\n• Ny matoanteny (verbe) sy ny mpamari-toetra (adjectif) no fototry ny fehezanteny.\n• Amin'ny famakafakana lahatsoratra : tadiavo ny hevitra fototra sy ny hevitra manohana.",
            simpleExplanation = "Rehefa mamaly fanontaniana amin'ny taranja Malagasy :\n1. Vakio tsara indroa ny lahatsoratra.\n2. Avereno amin'ny fehezanteny feno ny valiny.\n3. Ampiasao ohabolana mifanaraka amin'ny lohahevitra rehefa manoratra famelabelarana.",
            cards = listOf(
                "Inona no dikan'ny hoe « Izay mitambatra vato, izay misaraka fasika » ?" to "Ny firaisankina no mahatonga ny olona ho mafy orina sy hahomby.",
                "Inona no atao hoe matoanteny ?" to "Teny milaza asa na toetra ao amin'ny fehezanteny (verbe)."
            ),
            quiz = listOf(
                QuizQuestion(
                    "Inona no hevitry ny ohabolana « Ny firaisan-kina no hery » ?",
                    listOf("Ny fiaraha-miasa no maharesy ny olana", "Tsara ny mandeha irery", "Ny hery dia tsy ilaina", "Tsy tokony hiteny"),
                    0,
                    "Ny ohabolana dia manantitrantitra ny lanjan'ny firaisankina sy ny fiaraha-miasa."
                )
            )
        )
    )

    fun answerOffline(
        query: String,
        allNotes: List<NoteEntity>,
        selectedNote: NoteEntity?,
    ): OfflineAnswer {
        val normQuery = normalize(query)
        val tokens = tokenize(normQuery)

        // 1. Check for revision plan / method questions
        if (tokens.any { it in setOf("plan", "organiser", "reviser", "retenir", "memoire", "bepc", "cepe", "bac") } &&
            selectedNote == null
        ) {
            val subjectList = allNotes.map { it.subjectName }.distinct().take(4).joinToString(", ")
            val extra = if (subjectList.isNotBlank()) {
                "\n\nTes matières enregistrées : $subjectList. Utilise l'onglet Planning > Semaine pour réserver 30 à 45 min par séance avec un rappel."
            } else ""
            val topic = curriculumTopics.first { it.subject == "Français" }
            return OfflineAnswer(
                text = "**Mode hors ligne**\n\n${topic.simpleExplanation}$extra",
                matchedTopic = topic.title
            )
        }

        // 2. Check selected note first if user is asking about their current fiche
        if (selectedNote != null) {
            val bodyLower = normalize(selectedNote.title + " " + selectedNote.body)
            val overlap = tokens.count { bodyLower.contains(it) }
            if (overlap > 0 || tokens.any { it in setOf("resume", "resumer", "explique", "expliquer", "cours", "fiche", "exemple") }) {
                val summary = if (tokens.any { it in setOf("resume", "resumer", "points") }) {
                    summarizeNoteOffline(selectedNote)
                } else {
                    explainSimplyOffline(selectedNote)
                }
                return OfflineAnswer(
                    text = "**Mode hors ligne — d'après ta fiche « ${selectedNote.title} »**\n\n$summary",
                    matchedTopic = selectedNote.title
                )
            }
        }

        // 3. Score user notes + built-in curriculum
        val bestNote = allNotes.maxByOrNull { note ->
            val text = normalize("${note.title} ${note.subjectName} ${note.body}")
            tokens.sumOf { tok ->
                var score = 0
                if (normalize(note.title).contains(tok)) score += 4
                if (text.contains(tok)) score += 1
                score
            }
        }
        val bestNoteScore = bestNote?.let { note ->
            val text = normalize("${note.title} ${note.subjectName} ${note.body}")
            tokens.sumOf { tok ->
                (if (normalize(note.title).contains(tok)) 4 else 0) + (if (text.contains(tok)) 1 else 0)
            }
        } ?: 0

        val bestTopic = curriculumTopics.maxByOrNull { topic ->
            val haystack = normalize("${topic.title} ${topic.subject} ${topic.keywords.joinToString(" ")} ${topic.summary}")
            tokens.sumOf { tok ->
                var score = 0
                if (topic.keywords.any { it.contains(tok) || tok.contains(it) }) score += 5
                if (haystack.contains(tok)) score += 1
                score
            }
        }
        val bestTopicScore = bestTopic?.let { topic ->
            val haystack = normalize("${topic.title} ${topic.subject} ${topic.keywords.joinToString(" ")} ${topic.summary}")
            tokens.sumOf { tok ->
                (if (topic.keywords.any { it.contains(tok) || tok.contains(it) }) 5 else 0) +
                    (if (haystack.contains(tok)) 1 else 0)
            }
        } ?: 0

        if (bestTopic != null && bestTopicScore >= 3 && bestTopicScore >= bestNoteScore) {
            return OfflineAnswer(
                text = "**Mode hors ligne — ${bestTopic.title} (${bestTopic.subject})**\n\n" +
                    "${bestTopic.simpleExplanation}\n\n**Points clés à retenir :**\n${bestTopic.summary}",
                matchedTopic = bestTopic.title
            )
        }

        if (bestNote != null && bestNoteScore >= 2) {
            val relevantSentences = extractKeySentences(bestNote.body, tokens, 4)
            val excerpt = if (relevantSentences.isNotEmpty()) {
                relevantSentences.joinToString("\n") { "• $it" }
            } else {
                summarizeNoteOffline(bestNote)
            }
            return OfflineAnswer(
                text = "**Mode hors ligne — d'après ta fiche « ${bestNote.title} » (${bestNote.subjectName})**\n\n$excerpt",
                matchedTopic = bestNote.title
            )
        }

        // 4. Honest helpful fallback when offline and topic isn't in local notes
        val availableFiches = allNotes.take(4).joinToString(", ") { "« ${it.title} »" }
        return OfflineAnswer(
            text = "**Mode hors ligne**\n\n" +
                "Je suis actuellement hors ligne, donc je ne peux pas interroger Gemini sur le cloud pour ce sujet précis.\n\n" +
                "• En hors ligne, je peux répondre à partir de tes fiches (${availableFiches.ifBlank { "ajoutes-en une dans Fiches" }}) et des notions de base (Pythagore, Thalès, Photosynthèse, Indépendance 1960, Loi d'Ohm, Malagasy).\n" +
                "• Sélectionne une fiche de référence ci-dessus ou reconnecte-toi à Internet pour poser n'importe quelle question à Gemini."
        )
    }

    fun summarizeNoteOffline(note: NoteEntity): String {
        val sentences = splitSentences(note.body)
        if (sentences.isEmpty()) return "• ${note.title} (${note.subjectName})"
        val picked = sentences.take(5)
        return picked.joinToString("\n") { "• $it" }
    }

    fun explainSimplyOffline(note: NoteEntity): String {
        val normTitle = normalize("${note.title} ${note.body}")
        val matched = curriculumTopics.firstOrNull { t ->
            t.keywords.any { normTitle.contains(it) }
        }
        if (matched != null) {
            return "${matched.simpleExplanation}\n\nPoints clés :\n${matched.summary}"
        }
        val sentences = splitSentences(note.body)
        val first = sentences.firstOrNull().orEmpty()
        val rest = sentences.drop(1).take(3)
        return buildString {
            append("En bref (${note.subjectName}) : $first")
            if (rest.isNotEmpty()) {
                append("\n\nÀ retenir étape par étape :\n")
                rest.forEach { append("• $it\n") }
            }
        }.trim()
    }

    fun draftNoteOffline(title: String, subject: String, existingDraft: String): String {
        val norm = normalize("$title $subject")
        val matched = curriculumTopics.firstOrNull { t ->
            t.keywords.any { norm.contains(it) }
        }
        if (matched != null && existingDraft.isBlank()) {
            return "${matched.summary}\n\nExplication simple :\n${matched.simpleExplanation}"
        }
        return buildString {
            append("$title ($subject)\n\n")
            append("1. Définition / Idée principale :\n")
            append(if (existingDraft.isNotBlank()) existingDraft.trim() else "- Résume ici la notion essentielle en une phrase simple.")
            append("\n\n2. Points clés à retenir :\n")
            append("- Formule, date ou règle n°1\n")
            append("- Point important n°2\n")
            append("\n3. Exemple d'application :\n")
            append("- Ajoute un exemple concret ou un exercice corrigé.")
        }
    }

    fun generateFlashcardsOffline(sourceText: String, notes: List<NoteEntity>, count: Int): List<Pair<String, String>> {
        val norm = normalize(sourceText)
        val matchedTopic = curriculumTopics.firstOrNull { topic ->
            topic.keywords.any { norm.contains(it) }
        }
        if (matchedTopic != null) {
            return matchedTopic.cards.take(count)
        }

        val sentences = splitSentences(sourceText)
        val generated = mutableListOf<Pair<String, String>>()
        sentences.forEachIndexed { idx, sentence ->
            val colonParts = sentence.split(":", limit = 2)
            if (colonParts.size == 2 && colonParts[0].trim().length in 3..60 && colonParts[1].trim().length >= 8) {
                generated += ("Qu'est-ce que / Que signifie « ${colonParts[0].trim()} » ?" to colonParts[1].trim())
            } else if (sentence.length >= 20) {
                generated += ("Point clé n°${idx + 1} : que faut-il retenir ?" to sentence.trim())
            }
        }
        if (generated.isNotEmpty()) return generated.take(count)

        val fallbackNote = notes.firstOrNull()
        if (fallbackNote != null) {
            return splitSentences(fallbackNote.body).take(count).mapIndexed { i, s ->
                "${fallbackNote.title} — Point ${i + 1}" to s
            }
        }
        return curriculumTopics.first().cards.take(count)
    }

    fun generateQuizOffline(sourceText: String, count: Int): List<QuizQuestion> {
        val norm = normalize(sourceText)
        val matched = curriculumTopics.filter { topic ->
            topic.keywords.any { norm.contains(it) } || normalize(topic.subject).let { norm.contains(it) }
        }
        val pool = if (matched.isNotEmpty()) {
            matched.flatMap { it.quiz }
        } else {
            val extracted = extractClozeQuizFromText(sourceText)
            if (extracted.size >= 2) extracted else curriculumTopics.flatMap { it.quiz }
        }
        return pool.shuffled().take(count.coerceIn(1, 10))
    }

    fun sampleOfflineQuiz(): List<QuizQuestion> = curriculumTopics.first().quiz

    private fun extractClozeQuizFromText(sourceText: String): List<QuizQuestion> {
        val sentences = splitSentences(sourceText).filter { it.length in 25..180 }
        if (sentences.size < 2) return emptyList()
        val wordsPool = sourceText.split(Regex("[\\s,;:.!?()«»\"']+"))
            .map { it.trim() }
            .filter { it.length >= 5 }
            .distinct()
        val questions = mutableListOf<QuizQuestion>()
        for (sentence in sentences.take(6)) {
            val target = sentence.split(Regex("[\\s,;:.!?()«»\"']+"))
                .firstOrNull { it.length >= 6 } ?: continue
            val masked = sentence.replaceFirst(target, "______")
            val distractors = wordsPool.filter { !it.equals(target, ignoreCase = true) }.shuffled().take(3)
            if (distractors.size < 3) continue
            val options = (listOf(target) + distractors).shuffled()
            questions += QuizQuestion(
                question = "Complète cette phrase de cours : « $masked »",
                options = options,
                answerIndex = options.indexOf(target),
                explanation = "Dans la fiche : $sentence"
            )
        }
        return questions
    }

    private fun splitSentences(text: String): List<String> =
        text.split(Regex("(?<=[.!?])\\s+|\\n+"))
            .map { it.trim().trimStart('-', '•', '*').trim() }
            .filter { it.length >= 12 }

    private fun extractKeySentences(text: String, queryTokens: List<String>, max: Int): List<String> {
        val sentences = splitSentences(text)
        return sentences
            .sortedByDescending { s ->
                val ns = normalize(s)
                queryTokens.count { ns.contains(it) }
            }
            .take(max)
    }

    private fun normalize(input: String): String {
        val decomposed = Normalizer.normalize(input.lowercase(), Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
    }

    private fun tokenize(norm: String): List<String> =
        norm.split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 3 }
            .distinct()
}
