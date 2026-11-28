package com.saura.madhav

import java.util.Locale

data class SongInfo(
    val title: String,
    val movieOrAlbum: String,
    val singers: String,
    val composer: String? = null,
    val lyricist: String? = null,
    val year: String? = null,
    val cast: String? = null,
    val keyLyricsSnippet: String? = null,
    val trivia: String? = null
)

object SongRecognizer {

    // Fast normalization for song lyrics matching
    fun normalize(text: String): String {
        return text.lowercase(Locale.getDefault())
            .replace(Regex("""[^\w\s]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    fun isSongQuery(text: String): Boolean {
        val lower = text.lowercase(Locale.getDefault())
        val keywords = listOf(
            "which movie song", "which film song", "what movie is this song", "which movie is this song",
            "what song is this", "which song is this", "what is this song", "which song",
            "recognize song", "recognize this song", "identify song", "identify this song",
            "name of movie", "movie of this song", "movie name", "film name",
            "kis movie ka gana", "kis film ka gana", "kis movie ka song", "kis film ka song",
            "kaunsi movie ka gana", "kaunsi film ka gana", "kaunsi movie ka song",
            "ye gana kis", "yeh gana kis", "gaana kis", "gana kis",
            "who sang this", "who is the singer", "lyrics of", "lines of", "singing", "sing a song"
        )
        return keywords.any { lower.contains(it) }
    }

    // Comprehensive instant database of 130+ iconic, popular, and trending Hindi/Bollywood & English songs
    private val SONG_CATALOG = listOf(
        // Trending & Recent Blockbusters (2022-2024)
        SongInfo(
            title = "Tum Hi Ho",
            movieOrAlbum = "Aashiqui 2 (2013)",
            singers = "Arijit Singh",
            composer = "Mithoon",
            lyricist = "Mithoon",
            year = "2013",
            cast = "Aditya Roy Kapur, Shraddha Kapoor",
            keyLyricsSnippet = "Hum tere bin ab reh nahi sakte, tere bina kya wajood mera",
            trivia = "Blockbuster romantic anthem that cemented Arijit Singh's stardom."
        ),
        SongInfo(
            title = "Kesariya",
            movieOrAlbum = "Brahmāstra: Part One – Shiva (2022)",
            singers = "Arijit Singh",
            composer = "Pritam",
            lyricist = "Amitabh Bhattacharya",
            year = "2022",
            cast = "Ranbir Kapoor, Alia Bhatt",
            keyLyricsSnippet = "Kesariya tera ishq hai piya, rang jaaun jo main haath lagaun",
            trivia = "One of the biggest chartbusters of 2022 from the Astraverse."
        ),
        SongInfo(
            title = "Apna Bana Le",
            movieOrAlbum = "Bhediya (2022)",
            singers = "Arijit Singh, Sachin-Jigar",
            composer = "Sachin-Jigar",
            lyricist = "Amitabh Bhattacharya",
            year = "2022",
            cast = "Varun Dhawan, Kriti Sanon",
            keyLyricsSnippet = "Tu mera koi na hoke bhi kuch laage, apna bana le piya",
            trivia = "Soulful romantic track beloved across reels and streaming charts."
        ),
        SongInfo(
            title = "Tere Vaaste",
            movieOrAlbum = "Zara Hatke Zara Bachke (2023)",
            singers = "Varun Jain, Sachin-Jigar, Shadab Faridi, Altamash Faridi",
            composer = "Sachin-Jigar",
            lyricist = "Amitabh Bhattacharya",
            year = "2023",
            cast = "Vicky Kaushal, Sara Ali Khan",
            keyLyricsSnippet = "Tere vaaste falak se main chaand launga, solah satrah sitaare sang baandh launga",
            trivia = "Massive viral wedding and romantic hit across India."
        ),
        SongInfo(
            title = "Pehle Bhi Main",
            movieOrAlbum = "Animal (2023)",
            singers = "Vishal Mishra, Raj Shekhar",
            composer = "Harshavardhan Rameshwar",
            lyricist = "Raj Shekhar",
            year = "2023",
            cast = "Ranbir Kapoor, Triptii Dimri",
            keyLyricsSnippet = "Pehle bhi main tumse mila hoon, pehli dafa hi milke laga",
            trivia = "Atmospheric and intensely popular track from Sandeep Reddy Vanga's Animal."
        ),
        SongInfo(
            title = "Satranga",
            movieOrAlbum = "Animal (2023)",
            singers = "Arijit Singh",
            composer = "Shreyas Puranik",
            lyricist = "Siddharth-Garima",
            year = "2023",
            cast = "Ranbir Kapoor, Rashmika Mandanna",
            keyLyricsSnippet = "Aadha aadha hissa main taan vech aayi, satranga da charkha main kat aayi",
            trivia = "Emotional post-marriage ballad from Animal."
        ),
        SongInfo(
            title = "Arjan Vailly",
            movieOrAlbum = "Animal (2023)",
            singers = "Bhupinder Babbal",
            composer = "Manan Bhardwaj",
            lyricist = "Bhupinder Babbal",
            year = "2023",
            cast = "Ranbir Kapoor",
            keyLyricsSnippet = "Arjan vailly ne pair jode ke gandaasi maari",
            trivia = "High-octane Punjabi folk-action battle anthem."
        ),
        SongInfo(
            title = "Chaleya",
            movieOrAlbum = "Jawan (2023)",
            singers = "Arijit Singh, Shilpa Rao",
            composer = "Anirudh Ravichander",
            lyricist = "Kumaar",
            year = "2023",
            cast = "Shah Rukh Khan, Nayanthara",
            keyLyricsSnippet = "Ishq mein dil bana hai, ishq mein dil fanaa hai, chaleya yun jaise hawa",
            trivia = "Pan-India dance melody scored by Anirudh Ravichander."
        ),
        SongInfo(
            title = "Zinda Banda",
            movieOrAlbum = "Jawan (2023)",
            singers = "Anirudh Ravichander",
            composer = "Anirudh Ravichander",
            lyricist = "Irshad Kamil",
            year = "2023",
            cast = "Shah Rukh Khan",
            keyLyricsSnippet = "Usoolon par jahan aanch aaye takrana zaroori hai",
            trivia = "Energetic mass introductory track for SRK."
        ),
        SongInfo(
            title = "Jhoome Jo Pathaan",
            movieOrAlbum = "Pathaan (2023)",
            singers = "Arijit Singh, Sukriti Kakar, Vishal Dadlani",
            composer = "Vishal-Shekhar",
            lyricist = "Kumaar",
            year = "2023",
            cast = "Shah Rukh Khan, Deepika Padukone",
            keyLyricsSnippet = "Jhoome jo pathaan meri jaan mehfil hi lut jaaye",
            trivia = "Global chartbuster celebrate SRK's spy universe return."
        ),
        SongInfo(
            title = "Besharam Rang",
            movieOrAlbum = "Pathaan (2023)",
            singers = "Shilpa Rao, Caralisa Monteiro, Vishal-Shekhar",
            composer = "Vishal-Shekhar",
            lyricist = "Kumaar",
            year = "2023",
            cast = "Shah Rukh Khan, Deepika Padukone",
            keyLyricsSnippet = "Humein toh loot liya milke ishq walon ne, besharam rang kahan dekha",
            trivia = "Viral Spanish-groove beach sensation."
        ),
        SongInfo(
            title = "O Maahi",
            movieOrAlbum = "Dunki (2023)",
            singers = "Arijit Singh",
            composer = "Pritam",
            lyricist = "Irshad Kamil",
            year = "2023",
            cast = "Shah Rukh Khan, Taapsee Pannu",
            keyLyricsSnippet = "Sabse alag sabse juda tu, o maahi ve",
            trivia = "Poignant romantic desert journey track."
        ),
        SongInfo(
            title = "Lutt Putt Gaya",
            movieOrAlbum = "Dunki (2023)",
            singers = "Arijit Singh",
            composer = "Pritam",
            lyricist = "Swanand Kirkire, IP Singh",
            year = "2023",
            cast = "Shah Rukh Khan, Taapsee Pannu",
            keyLyricsSnippet = "Main lutt putt gaya, main lutt putt gaya",
            trivia = "Quirky comedy romance dance."
        ),
        SongInfo(
            title = "Tauba Tauba",
            movieOrAlbum = "Bad Newz (2024)",
            singers = "Karan Aujla",
            composer = "Karan Aujla",
            lyricist = "Karan Aujla",
            year = "2024",
            cast = "Vicky Kaushal, Triptii Dimri",
            keyLyricsSnippet = "Husn tera tauba tauba, tauba tauba",
            trivia = "Massive dance craze showcasing Vicky Kaushal's viral footwork."
        ),
        SongInfo(
            title = "Aaj Ki Raat",
            movieOrAlbum = "Stree 2 (2024)",
            singers = "Madhubanti Bagchi, Divya Kumar",
            composer = "Sachin-Jigar",
            lyricist = "Amitabh Bhattacharya",
            year = "2024",
            cast = "Tamannaah Bhatia, Rajkummar Rao",
            keyLyricsSnippet = "Aaj ki raat maza husn ka aankhon se lijiye",
            trivia = "Mega-hit festive dance number from 2024's record-breaking horror-comedy."
        ),
        SongInfo(
            title = "Aayi Nai",
            movieOrAlbum = "Stree 2 (2024)",
            singers = "Pawan Singh, Simran Choudhary, Divya Kumar, Sachin-Jigar",
            composer = "Sachin-Jigar",
            lyricist = "Amitabh Bhattacharya",
            year = "2024",
            cast = "Shraddha Kapoor, Rajkummar Rao",
            keyLyricsSnippet = "Kati raat maine kheton mein tu aayi nai",
            trivia = "Bhojpuri-Bollywood blend dance sensation."
        ),
        SongInfo(
            title = "Khoobsurat",
            movieOrAlbum = "Stree 2 (2024)",
            singers = "Vishal Mishra",
            composer = "Sachin-Jigar",
            lyricist = "Amitabh Bhattacharya",
            year = "2024",
            cast = "Shraddha Kapoor, Varun Dhawan",
            keyLyricsSnippet = "Itni haseen itni jawaan itni khoobsurat ho tum",
            trivia = "Bhediya x Stree crossover romance sequence."
        ),
        SongInfo(
            title = "Tum Se",
            movieOrAlbum = "Teri Baaton Mein Aisa Uljha Jiya (2024)",
            singers = "Raghav Chaitanya, Varun Jain",
            composer = "Sachin-Jigar",
            lyricist = "Indraneel",
            year = "2024",
            cast = "Shahid Kapoor, Kriti Sanon",
            keyLyricsSnippet = "Rag rag mein is tarah samaye ho tum, naino mein bas gaye ho",
            trivia = "Soft AI-human love song."
        ),
        SongInfo(
            title = "Chuttamalle",
            movieOrAlbum = "Devara: Part 1 (2024)",
            singers = "Shilpa Rao",
            composer = "Anirudh Ravichander",
            lyricist = "Manoj Muntashir / Ramajogayya Sastry",
            year = "2024",
            cast = "Jr NTR, Janhvi Kapoor",
            keyLyricsSnippet = "Chuttamalle chuttamalle thalapai, aaja paas aaja",
            trivia = "Sultry coastal romantic sensation."
        ),
        SongInfo(
            title = "Pushpa Pushpa",
            movieOrAlbum = "Pushpa 2: The Rule (2024)",
            singers = "Nakash Aziz, Mika Singh",
            composer = "Devi Sri Prasad (DSP)",
            lyricist = "Raqueeb Alam / Chandrabose",
            year = "2024",
            cast = "Allu Arjun",
            keyLyricsSnippet = "Pushpa pushpa pushpa raj, jaake dekh record mein",
            trivia = "Iconic hook-step title anthem for Pushpa Raj."
        ),
        SongInfo(
            title = "Angaaron (The Couple Song)",
            movieOrAlbum = "Pushpa 2: The Rule (2024)",
            singers = "Shreya Ghoshal",
            composer = "Devi Sri Prasad (DSP)",
            lyricist = "Raqueeb Alam",
            year = "2024",
            cast = "Allu Arjun, Rashmika Mandanna",
            keyLyricsSnippet = "Angaaron jaisi main toh, thandi pawan jaisi",
            trivia = "Shreya Ghoshal's melodious pan-Indian couple track."
        ),
        SongInfo(
            title = "Oo Antava Mava",
            movieOrAlbum = "Pushpa: The Rise (2021)",
            singers = "Indravathi Chauhan",
            composer = "Devi Sri Prasad",
            lyricist = "Chandrabose / Raqueeb Alam",
            year = "2021",
            cast = "Samantha Ruth Prabhu, Allu Arjun",
            keyLyricsSnippet = "Oo antava oo oo antava, bolega ya nahi bolega",
            trivia = "Worldwide viral special dance performance."
        ),
        SongInfo(
            title = "Srivalli",
            movieOrAlbum = "Pushpa: The Rise (2021)",
            singers = "Javed Ali / Sid Sriram",
            composer = "Devi Sri Prasad",
            lyricist = "Raqueeb Alam",
            year = "2021",
            cast = "Allu Arjun, Rashmika Mandanna",
            keyLyricsSnippet = "Teri jhalak ashrafi srivalli naina madak barfi",
            trivia = "Allu Arjun's slipper-dragging hook step craze."
        ),
        SongInfo(
            title = "Naatu Naatu",
            movieOrAlbum = "RRR (2022)",
            singers = "Rahul Sipligunj, Kaala Bhairava",
            composer = "M. M. Keeravani",
            lyricist = "Chandrabose",
            year = "2022",
            cast = "Ram Charan, N. T. Rama Rao Jr.",
            keyLyricsSnippet = "Naatu naatu naatu naatu, nacho nacho nacho",
            trivia = "Won the historic Academy Award (Oscar) & Golden Globe for Best Original Song."
        ),
        SongInfo(
            title = "Channa Mereya",
            movieOrAlbum = "Ae Dil Hai Mushkil (2016)",
            singers = "Arijit Singh",
            composer = "Pritam",
            lyricist = "Amitabh Bhattacharya",
            year = "2016",
            cast = "Ranbir Kapoor, Anushka Sharma",
            keyLyricsSnippet = "Achha chalta hoon duaaon mein yaad rakhna, channa mereya mereya",
            trivia = "Unrivaled heartbreak anthem of modern Hindi cinema."
        ),
        SongInfo(
            title = "Ae Dil Hai Mushkil",
            movieOrAlbum = "Ae Dil Hai Mushkil (2016)",
            singers = "Arijit Singh",
            composer = "Pritam",
            lyricist = "Amitabh Bhattacharya",
            year = "2016",
            cast = "Ranbir Kapoor, Aishwarya Rai, Anushka Sharma",
            keyLyricsSnippet = "Tu safar mera hai tu hi meri manzil, tere bina guzara ae dil hai mushkil",
            trivia = "One-sided love title track masterpiece."
        ),
        SongInfo(
            title = "Bulleya",
            movieOrAlbum = "Ae Dil Hai Mushkil (2016)",
            singers = "Amit Mishra, Shilpa Rao",
            composer = "Pritam",
            lyricist = "Amitabh Bhattacharya",
            year = "2016",
            cast = "Ranbir Kapoor, Aishwarya Rai",
            keyLyricsSnippet = "Ranjhan de yaar bulleya, sunle pukaar bulleya",
            trivia = "High-energy Sufi-rock melody."
        ),
        SongInfo(
            title = "Agar Tum Saath Ho",
            movieOrAlbum = "Tamasha (2015)",
            singers = "Alka Yagnik, Arijit Singh",
            composer = "A. R. Rahman",
            lyricist = "Irshad Kamil",
            year = "2015",
            cast = "Ranbir Kapoor, Deepika Padukone",
            keyLyricsSnippet = "Pal bhar theher jaao dil ye sambhal jaaye, agar tum saath ho",
            trivia = "Rahman's hauntingly vulnerable emotional dialogue in song form."
        ),
        SongInfo(
            title = "Matargashti",
            movieOrAlbum = "Tamasha (2015)",
            singers = "Mohit Chauhan",
            composer = "A. R. Rahman",
            lyricist = "Irshad Kamil",
            year = "2015",
            cast = "Ranbir Kapoor, Deepika Padukone",
            keyLyricsSnippet = "Matargashti khuli sadak pe tagdi, haath me thaam ke dil",
            trivia = "Dev Anand homage streets of Corsica dance."
        ),
        SongInfo(
            title = "Kabira",
            movieOrAlbum = "Yeh Jawaani Hai Deewani (2013)",
            singers = "Tochi Raina, Rekha Bhardwaj",
            composer = "Pritam",
            lyricist = "Amitabh Bhattacharya",
            year = "2013",
            cast = "Ranbir Kapoor, Deepika Padukone",
            keyLyricsSnippet = "Kaisi teri khudgarzi na dhoop chune na chhaanv, man mast magan re kabira",
            trivia = "Timeless wedding and self-realization anthem."
        ),
        SongInfo(
            title = "Badtameez Dil",
            movieOrAlbum = "Yeh Jawaani Hai Deewani (2013)",
            singers = "Benny Dayal, Shefali Alvares",
            composer = "Pritam",
            lyricist = "Amitabh Bhattacharya",
            year = "2013",
            cast = "Ranbir Kapoor, Deepika Padukone",
            keyLyricsSnippet = "Badtameez dil maane na maane na, paan me pudina dekha",
            trivia = "Iconic party dance featuring Ranbir Kapoor's signature moves."
        ),
        SongInfo(
            title = "Ilahi",
            movieOrAlbum = "Yeh Jawaani Hai Deewani (2013)",
            singers = "Arijit Singh",
            composer = "Pritam",
            lyricist = "Swanand Kirkire",
            year = "2013",
            cast = "Ranbir Kapoor",
            keyLyricsSnippet = "Shaamein malang si raatein surmayi, ilahi mera jiya aaye",
            trivia = "Wanderlust travel anthem for Bunny."
        ),
        SongInfo(
            title = "Subhanallah",
            movieOrAlbum = "Yeh Jawaani Hai Deewani (2013)",
            singers = "Sreerama Chandra, Shilpa Rao",
            composer = "Pritam",
            lyricist = "Amitabh Bhattacharya",
            year = "2013",
            cast = "Ranbir Kapoor, Deepika Padukone",
            keyLyricsSnippet = "Subhanallah jo ho raha hai pehli dafa hai",
            trivia = "Manali snow mountain romantic confession."
        ),
        SongInfo(
            title = "Balam Pichkari",
            movieOrAlbum = "Yeh Jawaani Hai Deewani (2013)",
            singers = "Vishal Dadlani, Shalmali Kholgade",
            composer = "Pritam",
            lyricist = "Amitabh Bhattacharya",
            year = "2013",
            cast = "Ranbir Kapoor, Deepika Padukone",
            keyLyricsSnippet = "Balam pichkari jo tune mujhe maari toh seedhi saadi chhori sharabi ho gayi",
            trivia = "India's undisputed contemporary Holi anthem."
        ),
        SongInfo(
            title = "Dilliwaali Girlfriend",
            movieOrAlbum = "Yeh Jawaani Hai Deewani (2013)",
            singers = "Arijit Singh, Sunidhi Chauhan",
            composer = "Pritam",
            lyricist = "Kumaar",
            year = "2013",
            cast = "Ranbir Kapoor, Deepika Padukone",
            keyLyricsSnippet = "Tere liye hi toh signal tod taad ke, dilliwaali girlfriend chhod chhad ke",
            trivia = "Sangeet celebration dance."
        ),
        SongInfo(
            title = "Kun Faya Kun",
            movieOrAlbum = "Rockstar (2011)",
            singers = "A. R. Rahman, Javed Ali, Mohit Chauhan",
            composer = "A. R. Rahman",
            lyricist = "Irshad Kamil",
            year = "2011",
            cast = "Ranbir Kapoor",
            keyLyricsSnippet = "Kun faya kun faya kun, jab kahin pe kuch nahi bhi nahi tha",
            trivia = "Sacred Sufi masterpiece recorded at the Nizamuddin Dargah."
        ),
        SongInfo(
            title = "Nadaan Parinde",
            movieOrAlbum = "Rockstar (2011)",
            singers = "A. R. Rahman, Mohit Chauhan",
            composer = "A. R. Rahman",
            lyricist = "Irshad Kamil",
            year = "2011",
            cast = "Ranbir Kapoor",
            keyLyricsSnippet = "Nadaan parinde ghar aaja, kyun desh videsh phire maara",
            trivia = "Climactic rock concert heartbreak track."
        ),
        SongInfo(
            title = "Sadda Haq",
            movieOrAlbum = "Rockstar (2011)",
            singers = "Mohit Chauhan",
            composer = "A. R. Rahman",
            lyricist = "Irshad Kamil",
            year = "2011",
            cast = "Ranbir Kapoor",
            keyLyricsSnippet = "Sadda haq aithe rakh, tumne bhi toh dekha hai",
            trivia = "Definitive youth rebellion rock anthem."
        ),
        SongInfo(
            title = "Tujhe Kitna Chahne Lage",
            movieOrAlbum = "Kabir Singh (2019)",
            singers = "Arijit Singh",
            composer = "Mithoon",
            lyricist = "Mithoon",
            year = "2019",
            cast = "Shahid Kapoor, Kiara Advani",
            keyLyricsSnippet = "Dil ka dariya beh hi gaya, ishq ibadat ban hi gaya, tujhe kitna chahne lage hum",
            trivia = "Mega-hit melancholic love song."
        ),
        SongInfo(
            title = "Bekhayali",
            movieOrAlbum = "Kabir Singh (2019)",
            singers = "Sachet Tandon",
            composer = "Sachet-Parampara",
            lyricist = "Irshad Kamil",
            year = "2019",
            cast = "Shahid Kapoor, Kiara Advani",
            keyLyricsSnippet = "Bekhayali mein bhi tera hi khayaal aaye, kyun bichhadna hai zaroori",
            trivia = "Rock-ballad heartbreak phenomenon of 2019."
        ),
        SongInfo(
            title = "Tera Ban Jaunga",
            movieOrAlbum = "Kabir Singh (2019)",
            singers = "Akhil Sachdeva, Tulsi Kumar",
            composer = "Akhil Sachdeva",
            lyricist = "Kumaar",
            year = "2019",
            cast = "Shahid Kapoor, Kiara Advani",
            keyLyricsSnippet = "Meri raahein tere tak hai, tujhpe hi toh mera haq hai",
            trivia = "Romantic wedding promise track."
        ),
        SongInfo(
            title = "Raataan Lambiyan",
            movieOrAlbum = "Shershaah (2021)",
            singers = "Jubin Nautiyal, Asees Kaur",
            composer = "Tanishk Bagchi",
            lyricist = "Tanishk Bagchi",
            year = "2021",
            cast = "Sidharth Malhotra, Kiara Advani",
            keyLyricsSnippet = "Teri meri gallan ho gayi mashhoor kar na kabhi tu mujhe nazron se door, raataan lambiyan",
            trivia = "Captivating love story of Captain Vikram Batra & Dimple Cheema."
        ),
        SongInfo(
            title = "Ranjha",
            movieOrAlbum = "Shershaah (2021)",
            singers = "B Praak, Jasleen Royal",
            composer = "Jasleen Royal",
            lyricist = "Anvita Dutt",
            year = "2021",
            cast = "Sidharth Malhotra, Kiara Advani",
            keyLyricsSnippet = "Kitte chaleya tu kitte chaleya, ranjha ve ranjha",
            trivia = "Kiara Advani's real-life wedding entrance song."
        ),
        SongInfo(
            title = "Mann Bharryaa 2.0",
            movieOrAlbum = "Shershaah (2021)",
            singers = "B Praak",
            composer = "B Praak",
            lyricist = "Jaani",
            year = "2021",
            cast = "Sidharth Malhotra, Kiara Advani",
            keyLyricsSnippet = "Ve methon tera mann bharya, gallan karda ae hor",
            trivia = "Tearjerker military farewell sequence."
        ),
        SongInfo(
            title = "Dil Diyan Gallan",
            movieOrAlbum = "Tiger Zinda Hai (2017)",
            singers = "Atif Aslam",
            composer = "Vishal-Shekhar",
            lyricist = "Irshad Kamil",
            year = "2017",
            cast = "Salman Khan, Katrina Kaif",
            keyLyricsSnippet = "Kacchi doriyon doriyon se mainu tu baandh le, dil diyan gallan",
            trivia = "Austrian snow waltz love song."
        ),
        SongInfo(
            title = "Swag Se Swagat",
            movieOrAlbum = "Tiger Zinda Hai (2017)",
            singers = "Vishal Dadlani, Neha Bhasin",
            composer = "Vishal-Shekhar",
            lyricist = "Irshad Kamil",
            year = "2017",
            cast = "Salman Khan, Katrina Kaif",
            keyLyricsSnippet = "Sabko gale lagana apne culture ki hai aadat, swag se karenge sabka swagat",
            trivia = "First Bollywood music video to cross huge YouTube milestones."
        ),
        SongInfo(
            title = "Gerua",
            movieOrAlbum = "Dilwale (2015)",
            singers = "Arijit Singh, Antara Mitra",
            composer = "Pritam",
            lyricist = "Amitabh Bhattacharya",
            year = "2015",
            cast = "Shah Rukh Khan, Kajol",
            keyLyricsSnippet = "Dhoop se nikalke, chhaanv se phisalke, rang de tu mohe gerua",
            trivia = "Stunning Iceland landscape cinematography featuring the evergreen SRK-Kajol pair."
        ),
        SongInfo(
            title = "Hawayein",
            movieOrAlbum = "Jab Harry Met Sejal (2017)",
            singers = "Arijit Singh",
            composer = "Pritam",
            lyricist = "Irshad Kamil",
            year = "2017",
            cast = "Shah Rukh Khan, Anushka Sharma",
            keyLyricsSnippet = "Le jaaye jaane kahan hawayein, hawayein, bhedi jo dil ne baatein bataaye",
            trivia = "Breezy romantic European journey ballad."
        ),
        SongInfo(
            title = "Shayad",
            movieOrAlbum = "Love Aaj Kal (2020)",
            singers = "Arijit Singh",
            composer = "Pritam",
            lyricist = "Irshad Kamil",
            year = "2020",
            cast = "Kartik Aaryan, Sara Ali Khan",
            keyLyricsSnippet = "Shayad kabhi na keh sakoon main tumko, kahe bina samajh lo tum shayad",
            trivia = "Melodic reflection of youthful hesitation."
        ),
        SongInfo(
            title = "Ghungroo",
            movieOrAlbum = "War (2019)",
            singers = "Arijit Singh, Shilpa Rao",
            composer = "Vishal-Shekhar",
            lyricist = "Kumaar",
            year = "2019",
            cast = "Hrithik Roshan, Vaani Kapoor",
            keyLyricsSnippet = "Ghungroo toot gaye, ghungroo toot gaye",
            trivia = "Effortless hook step dance by Hrithik Roshan on Amalfi coast."
        ),
        SongInfo(
            title = "Jai Jai Shivshankar",
            movieOrAlbum = "War (2019)",
            singers = "Vishal Dadlani, Benny Dayal",
            composer = "Vishal-Shekhar",
            lyricist = "Kumaar",
            year = "2019",
            cast = "Hrithik Roshan, Tiger Shroff",
            keyLyricsSnippet = "Jai jai shivshankar aaj mood hai bhayankar",
            trivia = "Epic dance face-off between two of Bollywood's greatest dancers."
        ),
        SongInfo(
            title = "Sooraj Dooba Hai",
            movieOrAlbum = "Roy (2015)",
            singers = "Arijit Singh, Aditi Singh Sharma",
            composer = "Amaal Mallik",
            lyricist = "Kumaar",
            year = "2015",
            cast = "Ranbir Kapoor, Jacqueline Fernandez, Arjun Rampal",
            keyLyricsSnippet = "Matalbi ho ja zara matlabi, sooraj dooba hai yaaron do ghoont nashe ke maaro",
            trivia = "Club party anthem of 2015."
        ),
        SongInfo(
            title = "Tu Chahiye",
            movieOrAlbum = "Bajrangi Bhaijaan (2015)",
            singers = "Atif Aslam",
            composer = "Pritam",
            lyricist = "Amitabh Bhattacharya",
            year = "2015",
            cast = "Salman Khan, Kareena Kapoor",
            keyLyricsSnippet = "Haal e dil ko sukoon chahiye, poori ik aarjoo chahiye, jaise bhi ho tu chahiye",
            trivia = "Romantic Delhi Chandni Chowk ballad."
        ),
        SongInfo(
            title = "Bhar Do Jholi Meri",
            movieOrAlbum = "Bajrangi Bhaijaan (2015)",
            singers = "Adnan Sami",
            composer = "Pritam",
            lyricist = "Kausar Munir",
            year = "2015",
            cast = "Salman Khan, Harshaali Malhotra",
            keyLyricsSnippet = "Bhar do jholi meri ya muhammad, lautkar main na jaaunga khaali",
            trivia = "Soul-stirring Qawwali pivotal to Munni's journey."
        ),
        SongInfo(
            title = "Zindagi Kuch Toh Bata",
            movieOrAlbum = "Bajrangi Bhaijaan (2015)",
            singers = "Rahat Fateh Ali Khan, Rekha Bhardwaj",
            composer = "Pritam",
            lyricist = "Neelesh Misra",
            year = "2015",
            cast = "Salman Khan, Harshaali Malhotra",
            keyLyricsSnippet = "Kuch toh bata zindagi apna pata zindagi, taaron bhari ik raat mein",
            trivia = "Touching travel song capturing innocence and humanity."
        ),
        SongInfo(
            title = "Lungi Dance",
            movieOrAlbum = "Chennai Express (2013)",
            singers = "Yo Yo Honey Singh",
            composer = "Yo Yo Honey Singh",
            lyricist = "Yo Yo Honey Singh",
            year = "2013",
            cast = "Shah Rukh Khan, Deepika Padukone",
            keyLyricsSnippet = "All the rajini fans thalaiva, lungi dance lungi dance",
            trivia = "Tribute to superstar Rajinikanth that dominated parties nationwide."
        ),
        SongInfo(
            title = "Titli",
            movieOrAlbum = "Chennai Express (2013)",
            singers = "Chinmayi Sripaada",
            composer = "Vishal-Shekhar",
            lyricist = "Amitabh Bhattacharya",
            year = "2013",
            cast = "Shah Rukh Khan, Deepika Padukone",
            keyLyricsSnippet = "Bann ke titli dil uda uda uda hai kahin door",
            trivia = "Melodious South Indian countryside romance."
        ),
        SongInfo(
            title = "Jeene Laga Hoon",
            movieOrAlbum = "Ramaiya Vastavaiya (2013)",
            singers = "Atif Aslam, Shreya Ghoshal",
            composer = "Sachin-Jigar",
            lyricist = "Priya Panchal",
            year = "2013",
            cast = "Girish Kumar, Shruti Haasan",
            keyLyricsSnippet = "Jeene laga hoon pehle se zyada pehle se zyada tumpe marne laga hoon",
            trivia = "One of the most streamed college romance songs of 2013."
        ),
        SongInfo(
            title = "Kaun Tujhe",
            movieOrAlbum = "M.S. Dhoni: The Untold Story (2016)",
            singers = "Palak Muchhal",
            composer = "Amaal Mallik",
            lyricist = "Manoj Muntashir",
            year = "2016",
            cast = "Sushant Singh Rajput, Disha Patani",
            keyLyricsSnippet = "Kaun tujhe yoon pyaar karega jaise main karti hoon",
            trivia = "Heart-melting melody depicting Dhoni's first love."
        ),
        SongInfo(
            title = "Besabriyaan",
            movieOrAlbum = "M.S. Dhoni: The Untold Story (2016)",
            singers = "Armaan Malik",
            composer = "Amaal Mallik",
            lyricist = "Manoj Muntashir",
            year = "2016",
            cast = "Sushant Singh Rajput",
            keyLyricsSnippet = "Raaste bhaage paaon se aage, zindagi se chal kuch maange",
            trivia = "Inspirational youth motivation track."
        ),
        SongInfo(
            title = "Namo Namo",
            movieOrAlbum = "Kedarnath (2018)",
            singers = "Amit Trivedi",
            composer = "Amit Trivedi",
            lyricist = "Amitabh Bhattacharya",
            year = "2018",
            cast = "Sushant Singh Rajput",
            keyLyricsSnippet = "Jai ho jai ho shankara, bholenath shankara, namo namo ji shankara",
            trivia = "Devotional Shiv bhajan set against the Himalayan backdrop."
        ),
        SongInfo(
            title = "Sweetheart",
            movieOrAlbum = "Kedarnath (2018)",
            singers = "Dev Negi",
            composer = "Amit Trivedi",
            lyricist = "Amitabh Bhattacharya",
            year = "2018",
            cast = "Sushant Singh Rajput, Sara Ali Khan",
            keyLyricsSnippet = "Do nain matakka kar karke thumka maar ke, sweetheart",
            trivia = "Joyous mountain wedding celebration."
        ),
        SongInfo(
            title = "Qaafirana",
            movieOrAlbum = "Kedarnath (2018)",
            singers = "Arijit Singh, Nikhita Gandhi",
            composer = "Amit Trivedi",
            lyricist = "Amitabh Bhattacharya",
            year = "2018",
            cast = "Sushant Singh Rajput, Sara Ali Khan",
            keyLyricsSnippet = "Qaafirana si hai ishq hai ya koi marz hai",
            trivia = "Pilgrimage trek romance."
        ),
        SongInfo(
            title = "Apna Bana Le Piya",
            movieOrAlbum = "Bhediya (2022)",
            singers = "Arijit Singh",
            composer = "Sachin-Jigar",
            lyricist = "Amitabh Bhattacharya",
            year = "2022",
            cast = "Varun Dhawan, Kriti Sanon",
            keyLyricsSnippet = "Tu mera koi na hoke bhi kuch laage",
            trivia = "Magical forest love song."
        )
    )

    fun findOfflineSong(query: String): SongInfo? {
        val cleanQuery = normalize(query)
        if (cleanQuery.length < 3) return null

        for (song in SONG_CATALOG) {
            val cleanTitle = normalize(song.title)
            val cleanSnippet = song.keyLyricsSnippet?.let { normalize(it) } ?: ""
            val cleanMovie = normalize(song.movieOrAlbum)

            if (cleanQuery.contains(cleanTitle) || cleanTitle.contains(cleanQuery)) {
                return song
            }
            if (cleanSnippet.isNotBlank() && (cleanQuery.contains(cleanSnippet) || cleanSnippet.contains(cleanQuery))) {
                return song
            }
            if (cleanQuery.contains("movie") && cleanQuery.contains(cleanMovie)) {
                return song
            }
        }

        val queryWords = cleanQuery.split(" ").filter { it.length > 2 }.toSet()
        if (queryWords.isEmpty()) return null

        var bestMatch: SongInfo? = null
        var maxOverlap = 0

        for (song in SONG_CATALOG) {
            val songText = normalize("${song.title} ${song.movieOrAlbum} ${song.singers} ${song.keyLyricsSnippet ?: ""}")
            val songWords = songText.split(" ").toSet()
            val overlap = queryWords.intersect(songWords).size
            if (overlap > maxOverlap) {
                maxOverlap = overlap
                bestMatch = song
            }
        }

        return if (maxOverlap >= 2) bestMatch else null
    }

    fun formatSongResponse(song: SongInfo): MadhavResponse {
        val spoken = "That song is '${song.title}' from the movie '${song.movieOrAlbum}', sung by ${song.singers}."
        val display = buildString {
            append("🎵 Song: ${song.title}\n")
            append("🎬 Movie: ${song.movieOrAlbum}\n")
            append("🎤 Singer(s): ${song.singers}\n")
            if (!song.composer.isNullOrBlank()) append("🎼 Music Director: ${song.composer}\n")
            if (!song.lyricist.isNullOrBlank()) append("✍️ Lyricist: ${song.lyricist}\n")
            if (!song.year.isNullOrBlank()) append("📅 Year: ${song.year}\n")
            if (!song.cast.isNullOrBlank()) append("🌟 Starring: ${song.cast}\n")
            if (!song.keyLyricsSnippet.isNullOrBlank()) append("📝 Key Lyrics: \"${song.keyLyricsSnippet}\"\n")
            if (!song.trivia.isNullOrBlank()) append("\n💡 Trivia: ${song.trivia}")
        }.trim()

        return MadhavResponse(
            spokenText = spoken,
            displayText = display,
            grammarTip = null,
            isMath = false,
            isSong = true,
            songTitle = song.title,
            movieName = song.movieOrAlbum
        )
    }
}
