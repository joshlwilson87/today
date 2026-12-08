package com.today.reminders

import java.time.LocalDate

/** Offline Scripture excerpts. World English Bible Classic, public domain.
 * Source: https://ebible.org/eng-web/ . Preserve the translation label.
 */
internal object DailyScripture {
    internal val entries = listOf(
        "For God so loved the world, that he gave his only born Son, that whoever believes in him should not perish, but have eternal life.\nJohn 3:16 · WEB",
        "Yahweh is my shepherd: I shall lack nothing.\nPsalm 23:1 · WEB",
        "There is therefore now no condemnation to those who are in Christ Jesus, who don’t walk according to the flesh, but according to the Spirit.\nRomans 8:1 · WEB",
        "Rejoice in the Lord always! Again I will say, Rejoice!\nPhilippians 4:4 · WEB",
        "We love him, because he first loved us.\n1 John 4:19 · WEB",
        "Your word is a lamp to my feet, and a light for my path.\nPsalm 119:105 · WEB",
        "Come to me, all you who labor and are heavily burdened, and I will give you rest.\nMatthew 11:28 · WEB",
        "rejoicing in hope, enduring in troubles, continuing steadfastly in prayer,\nRomans 12:12 · WEB",
        "Jesus said to him, “I am the way, the truth, and the life. No one comes to the Father, except through me.”\nJohn 14:6 · WEB",
        "My help comes from Yahweh, who made heaven and earth.\nPsalm 121:2 · WEB",
        "casting all your worries on him, because he cares for you.\n1 Peter 5:7 · WEB",
        "for by grace you have been saved through faith, and that not of yourselves; it is the gift of God,\nEphesians 2:8 · WEB",
        "Oh taste and see that Yahweh is good. Blessed is the man who takes refuge in him.\nPsalm 34:8 · WEB",
        "Always rejoice. Pray without ceasing. In everything give thanks, for this is the will of God in Christ Jesus toward you.\n1 Thessalonians 5:16–18 · WEB",
        "This is my commandment, that you love one another, even as I have loved you.\nJohn 15:12 · WEB",
        "Jesus Christ is the same yesterday, today, and forever.\nHebrews 13:8 · WEB",
        "God is our refuge and strength, a very present help in trouble.\nPsalm 46:1 · WEB",
        "being confident of this very thing, that he who began a good work in you will complete it until the day of Jesus Christ.\nPhilippians 1:6 · WEB",
        "But if any of you lacks wisdom, let him ask of God, who gives to all liberally and without reproach; and it will be given to him.\nJames 1:5 · WEB",
        "Set your mind on the things that are above, not on the things that are on the earth.\nColossians 3:2 · WEB",
        "For Yahweh is good. His loving kindness endures forever, his faithfulness to all generations.\nPsalm 100:5 · WEB",
        "for we walk by faith, not by sight.\n2 Corinthians 5:7 · WEB",
        "The Word became flesh, and lived among us. We saw his glory, such glory as of the one and only Son of the Father, full of grace and truth.\nJohn 1:14 · WEB",
        "Now may the God of hope fill you with all joy and peace in believing, that you may abound in hope, in the power of the Holy Spirit.\nRomans 15:13 · WEB",
        "When I am afraid, I will put my trust in you.\nPsalm 56:3 · WEB",
        "He has shown you, O man, what is good. What does Yahweh require of you, but to act justly, to love mercy, and to walk humbly with your God?\nMicah 6:8 · WEB",
        "Let all that you do be done in love.\n1 Corinthians 16:14 · WEB",
        "Let’s therefore draw near with boldness to the throne of grace, that we may receive mercy, and may find grace for help in time of need.\nHebrews 4:16 · WEB",
        "Commit your way to Yahweh. Trust also in him, and he will do this:\nPsalm 37:5 · WEB",
        "But the fruit of the Spirit is love, joy, peace, patience, kindness, goodness, faith, gentleness, and self-control. Against such things there is no law.\nGalatians 5:22–23 · WEB"
    )
    fun select(day: LocalDate, mode: String, empty: Boolean, custom: String, translation: String): String? {
        if (mode == "off" || (!empty && mode != "always")) return null
        val lines = custom.lines().filter { it.isNotBlank() }
        val library = if (lines.isEmpty()) entries else lines.map { "$it ($translation)" }
        return library[Math.floorMod(day.toEpochDay(), library.size.toLong()).toInt()]
    }
}
