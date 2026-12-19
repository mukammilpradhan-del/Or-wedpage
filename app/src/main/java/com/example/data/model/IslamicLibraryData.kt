package com.example.data.model

data class ScriptureEntry(
    val id: String,
    val category: String,
    val sourceType: String, // "Quran" or "Hadith"
    val reference: String,
    val arabicText: String,
    val translation: String,
    val contextNote: String
)

data class DuaEntry(
    val id: String,
    val category: String,
    val title: String,
    val arabicText: String,
    val transliteration: String,
    val translation: String,
    val reference: String
)

object IslamicLibraryData {

    val scriptureEntries = listOf(
        ScriptureEntry(
            id = "q_1",
            category = "Mercy & Hope",
            sourceType = "Quran",
            reference = "Surah Az-Zumar (39:53)",
            arabicText = "قُلْ يَا عِبَادِيَ الَّذِينَ أَسْرَفُوا عَلَىٰ أَنفُسِهِمْ لَا تَقْنَطُوا مِن رَّحْمَةِ اللَّهِ ۚ إِنَّ اللَّهَ يَغْفِرُ الذُّنُوبَ جَمِيعًا",
            translation = "Say, 'O My servants who have transgressed against themselves, do not despair of the mercy of Allah. Indeed, Allah forgives all sins. Indeed, it is He who is the Forgiving, the Merciful.'",
            contextNote = "A foundational verse reminding believers that sincere repentance (Tawbah) is always open."
        ),
        ScriptureEntry(
            id = "q_2",
            category = "Patience & Ease",
            sourceType = "Quran",
            reference = "Surah Ash-Sharh (94:5–6)",
            arabicText = "فَإِنَّ مَعَ الْعُسْرِ يُسْرًا ۝ إِنَّ مَعَ الْعُسْرِ يُسْرًا",
            translation = "For indeed, with hardship will be ease. Indeed, with hardship will be ease.",
            contextNote = "Revealed to comfort the Prophet (peace be upon him); ease accompanies difficulty, not merely after it."
        ),
        ScriptureEntry(
            id = "q_3",
            category = "Remembrance",
            sourceType = "Quran",
            reference = "Surah Ar-Ra'd (13:28)",
            arabicText = "أَلَا بِذِكْرِ اللَّهِ تَطْمَئِنُّ الْقُلُوبُ",
            translation = "Unquestionably, by the remembrance of Allah hearts are assured and find peace.",
            contextNote = "Highlights Dhikr and reflection upon Allah's words as the anchor of inner tranquility."
        ),
        ScriptureEntry(
            id = "q_4",
            category = "Worship & Prayer",
            sourceType = "Quran",
            reference = "Surah Al-Baqarah (2:153)",
            arabicText = "يَا أَيُّهَا الَّذِينَ آمَنُوا اسْتَعِينُوا بِالصَّبْرِ وَالصَّلَاةِ ۚ إِنَّ اللَّهَ مَعَ الصَّابِرِينَ",
            translation = "O you who have believed, seek help through patience and prayer. Indeed, Allah is with the patient.",
            contextNote = "Establishes Sabr (perseverance) and Salah (prayer) as the two primary sources of spiritual strength."
        ),
        ScriptureEntry(
            id = "h_1",
            category = "Sincerity & Intention",
            sourceType = "Hadith",
            reference = "Sahih al-Bukhari 1 · Sahih Muslim 1907",
            arabicText = "إِنَّمَا الأَعْمَالُ بِالنِّيَّاتِ، وَإِنَّمَا لِكُلِّ امْرِئٍ مَا نَوَى",
            translation = "Actions are judged by intentions, and every person shall have only what they intended.",
            contextNote = "Narrated by Umar ibn al-Khattab (RA); Imam al-Bukhari placed this as the opening Hadith of his Sahih."
        ),
        ScriptureEntry(
            id = "h_2",
            category = "Character & Manners",
            sourceType = "Hadith",
            reference = "Jami' at-Tirmidhi 2003 (Sahih)",
            arabicText = "مَا شَيْءٌ أَثْقَلُ فِي مِيزَانِ الْمُؤْمِنِ يَوْمَ الْقِيَامَةِ مِنْ خُلُقٍ حَسَنٍ",
            translation = "Nothing is heavier on the believer's scale on the Day of Resurrection than good character.",
            contextNote = "Narrated by Abu al-Darda (RA); underscores the central place of Akhlaq (noble conduct) in Islam."
        ),
        ScriptureEntry(
            id = "h_3",
            category = "Seeking Knowledge",
            sourceType = "Hadith",
            reference = "Sahih Muslim 2699",
            arabicText = "مَنْ سَلَكَ طَرِيقًا يَلْتَمِسُ فِيهِ عِلْمًا، سَهَّلَ اللَّهُ لَهُ بِهِ طَرِيقًا إِلَى الْجَنَّةِ",
            translation = "Whoever follows a path in pursuit of knowledge, Allah will make easy for him a path to Paradise.",
            contextNote = "Narrated by Abu Hurairah (RA); encourages lifelong learning with sincere intention."
        ),
        ScriptureEntry(
            id = "h_4",
            category = "Consistency in Worship",
            sourceType = "Hadith",
            reference = "Sahih al-Bukhari 6464 · Sahih Muslim 783",
            arabicText = "أَحَبُّ الأَعْمَالِ إِلَى اللَّهِ أَدْوَمُهَا وَإِنْ قَلَّ",
            translation = "The most beloved deeds to Allah are those that are most consistent, even if they are small.",
            contextNote = "Narrated by Aishah (RA); encourages steady daily habits over unsustainable bursts."
        )
    )

    val duaEntries = listOf(
        DuaEntry(
            id = "d_1",
            category = "Seeking Knowledge",
            title = "Dua for Beneficial Knowledge",
            arabicText = "رَبِّ زِدْنِي عِلْمًا",
            transliteration = "Rabbi zidni 'ilma.",
            translation = "My Lord, increase me in knowledge.",
            reference = "Quran · Surah Ta-Ha (20:114)"
        ),
        DuaEntry(
            id = "d_2",
            category = "Daily Life",
            title = "Dua for Goodness in Both Worlds",
            arabicText = "رَبَّنَا آتِنَا فِي الدُّنْيَا حَسَنَةً وَفِي الْآخِرَةِ حَسَنَةً وَقِنَا عَذَابَ النَّارِ",
            transliteration = "Rabbana atina fid-dunya hasanatan wa fil-akhirati hasanatan wa qina 'adhaban-nar.",
            translation = "Our Lord, grant us good in this world and good in the Hereafter, and protect us from the punishment of the Fire.",
            reference = "Quran · Surah Al-Baqarah (2:201)"
        ),
        DuaEntry(
            id = "d_3",
            category = "Morning & Evening",
            title = "Seeking Help & Stewardship",
            arabicText = "يَا حَيُّ يَا قَيُّومُ بِرَحْمَتِكَ أَسْتَغِيثُ، أَصْلِحْ لِي شَأْنِي كُلَّهُ، وَلَا تَكِلْنِي إِلَى نَفْسِي طَرْفَةَ عَيْنٍ",
            transliteration = "Ya Hayyu ya Qayyum, bi-rahmatika astaghith, aslih li sha'ni kullahu, wa la takilni ila nafsi tarfata 'ayn.",
            translation = "O Ever-Living, O Sustainer, in Your mercy I seek relief. Set right all of my affairs and do not leave me to myself even for the blink of an eye.",
            reference = "Hisn al-Muslim · Sunan an-Nasa'i al-Kubra 10405 (Hasan)"
        ),
        DuaEntry(
            id = "d_4",
            category = "Forgiveness",
            title = "Prophet Yunus's Supplication in Distress",
            arabicText = "لَا إِلَٰهَ إِلَّا أَنتَ سُبْحَانَكَ إِنِّي كُنتُ مِنَ الظَّالِمِينَ",
            transliteration = "La ilaha illa Anta, subhanaka inni kuntu minaz-zalimin.",
            translation = "There is no deity except You; exalted are You. Indeed, I have been of the wrongdoers.",
            reference = "Quran · Surah Al-Anbiya (21:87)"
        ),
        DuaEntry(
            id = "d_5",
            category = "Guidance & Clarity",
            title = "Ease in Speech and Task",
            arabicText = "رَبِّ اشْرَحْ لِي صَدْرِي ۝ وَيَسِّرْ لِي أَمْرِي ۝ وَاحْلُلْ عُقْدَةً مِّن لِّسَانِي ۝ يَفْقَهُوا قَوْلِي",
            transliteration = "Rabbish-rah li sadri, wa yassir li amri, wahlul 'uqdatan min lisani, yafqahu qawli.",
            translation = "My Lord, expand for me my breast, ease for me my task, and untie the knot from my tongue that they may understand my speech.",
            reference = "Quran · Surah Ta-Ha (20:25–28)"
        ),
        DuaEntry(
            id = "d_6",
            category = "Before Sleep",
            title = "Supplication Before Sleeping",
            arabicText = "بِاسْمِكَ اللَّهُمَّ أَمُوتُ وَأَحْيَا",
            transliteration = "Bismika Allahumma amutu wa ahya.",
            translation = "In Your name, O Allah, I die (sleep) and I live (wake).",
            reference = "Sahih al-Bukhari 6324"
        ),
        DuaEntry(
            id = "d_7",
            category = "Parents & Family",
            title = "Dua for Parents",
            arabicText = "رَّبِّ ارْحَمْهُمَا كَمَا رَبَّيَانِي صَغِيرًا",
            transliteration = "Rabbir-hamhuma kama rabbayani saghira.",
            translation = "My Lord, have mercy upon them as they brought me up when I was small.",
            reference = "Quran · Surah Al-Isra (17:24)"
        )
    )
}
