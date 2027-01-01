package com.wasimaster.wmkeyboard.core.tools

import com.wasimaster.wmkeyboard.core.settings.NumberGrouping
import com.wasimaster.wmkeyboard.core.settings.ToolbarTool
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartSuggestTest {

    private val ctx = SmartSuggest.Context(
        precision = 4,
        enabledTools = ToolbarTool.entries,
    )

    private fun hit(text: String, context: SmartSuggest.Context = ctx) =
        SmartSuggest.detect(text, context)

    @Test
    fun calcOffersARoundedPreviewTier() {
        val tiers = hit("1/3")!!.tiers
        assertEquals("0.3333", tiers.first().result)
        assertEquals("~0.33", tiers.last().result)
        // Exact sums have nothing to round away.
        assertEquals(1, hit("12*4")!!.tiers.size)
    }

    @Test
    fun aSecondSumOnTheSameLineIsStillRead() {
        // The answer to the first sum sits in the character class the second
        // one is spelled with, so without looking past it "60 5*5" is all the
        // scanner sees and the chip goes quiet for the rest of the line.
        for (typed in listOf(
            "12*5=60 5*5=",
            "12*5=60  5*5=",
            "12*5=60. 5*5=",
            "12*5=60, 5*5=",
            "12*5=60 and 5*5=",
        )) {
            val h = hit(typed)
            assertNotNull("no hit for \"$typed\"", h)
            assertEquals(typed, SmartSuggest.Kind.CALC, h!!.kind)
            assertEquals(typed, "5*5", h.query)
            assertEquals(typed, "25", h.result)
            assertEquals(typed, 0, h.replaceSpan)
        }
        // Without the "=" the span still covers only the second expression.
        val open = hit("12*5=60  5*5")!!
        assertEquals("5*5", open.query)
        assertEquals(3, open.replaceSpan)
    }

    @Test
    fun theWholeExpressionStillWinsOverItsTail() {
        // Trying later starts must not shorten a sum that reads fine as typed.
        val h = hit("12 * 4 + 2")!!
        assertEquals("12 * 4 + 2", h.query)
        assertEquals("50", h.result)
    }

    @Test
    fun anAnswerFollowedByALoneNumberRaisesNothing() {
        assertNull(hit("1+1=2 3"))
        assertNull(hit("12*5=60"))
    }

    // ---- units ----

    // ---- arithmetic ----

    @Test
    fun sumsAreOfferedWithTheirResult() {
        assertEquals("48", hit("12*4")?.result)
        assertEquals("4", hit("2+2")?.result)
        assertEquals("3.5", hit("(3+4)/2")?.result)
        assertEquals(SmartSuggest.Kind.CALC, hit("12 × 4")?.kind)
    }

    @Test
    fun trailingEqualsAppendsInsteadOfReplacing() {
        val h = hit("12*4=")
        assertEquals("48", h?.result)
        assertEquals("nothing should be deleted after an explicit =", 0, h?.replaceSpan)
    }

    @Test
    fun datesAndPhoneNumbersAreNotSums() {
        assertNull(hit("12/04"))
        assertNull(hit("2024-07"))
        assertNull(hit("555-1234"))
        assertNull(hit("12/04/2025"))
        // Unless the user asks outright.
        assertEquals("3", hit("12/4=")?.result)
    }

    @Test
    fun numbersInsideALinkAreNotSums() {
        assertNull(hit("https://www.nature.com/articles/d41586-026-03638-3"))
        // The window has cut the scheme off; the domain and path still say link.
        assertNull(hit("see nature.com/articles/d41586-026-03638-3"))
        assertNull(hit("example.org?page=2+3"))
        assertNull(hit("wiki/item-12-4"))
        // A sum typed after a link, as its own word, still gets its chip.
        assertEquals("8", hit("https://example.com 12-4")?.result)
        assertEquals("3", hit("12/4")?.result)
    }

    @Test
    fun aShortSubtractionIsASumWithoutTheEquals() {
        // #545
        assertEquals("8", hit("12-4")?.result)
        assertEquals("75", hit("100-25")?.result)
        assertNull(hit("2024-25"))
    }

    @Test
    fun aPlainDivisionIsASumOfItsOwn() {
        assertEquals("0.5", hit("1/2")?.result)
        assertEquals("3", hit("12/4")?.result)
        assertEquals("1/2".length, hit("1/2")?.replaceSpan)
    }

    @Test
    fun countingOperatorsAreOffered() {
        assertEquals("60", hit("5p3")?.result)
        assertEquals("6", hit("4c2")?.result)
        assertEquals("120", hit("10C3")?.result)
        assertEquals(SmartSuggest.Kind.CALC, hit("5P3")?.kind)
    }

    @Test
    fun aStrayLetterBesideANumberIsNotACount() {
        // The letters only count glued between two digits.
        assertNull(hit("page 5 c 2"))
        assertNull(hit("chapter 3 p"))
        // A lone "5c" is still a temperature.
        assertEquals(SmartSuggest.Kind.UNIT, hit("5c")?.kind)
        // r cannot be bigger than n.
        assertNull(hit("2c5"))
    }

    @Test
    fun bareNumbersAreNotSums() {
        assertNull(hit("150"))
        assertNull(hit("3.14"))
        assertNull(hit("-42"))
    }

    @Test
    fun aTrailingPercentIsAPercentageNotADivision() {
        assertNull(hit("100%"))
        assertNull(hit("up 50%"))
        // Mixed with another operator it is arithmetic again — and an
        // added percentage is a share of the left side, so this is 50 + 5.
        assertEquals("55", hit("50+10%")?.result)
    }

    @Test
    fun rootsCountAsArithmeticEvenAtTheFront() {
        assertEquals("3", hit("√9")?.result)
    }

    @Test
    fun aTrailingSpaceStaysInsideTheSpan() {
        // The span has to cover the space too — deleting "expression.length"
        // characters would eat the space and leave the first digit behind.
        val h = hit("12*4 ")
        assertEquals("48", h?.result)
        assertEquals("12*4 ".length, h?.replaceSpan)
    }

    @Test
    fun aSumInsideASentenceStillOnlyReplacesTheSum() {
        val h = hit("the total is 12*4")
        assertEquals("48", h?.result)
        assertEquals("12*4".length, h?.replaceSpan)
    }

    // ---- tool keywords ----

    @Test
    fun keywordsOfferTheirTool() {
        val h = hit("wiki")
        assertEquals(SmartSuggest.Kind.TOOL, h?.kind)
        assertEquals(ToolbarTool.WIKIPEDIA, h?.tool)
        assertEquals("wiki".length, h?.replaceSpan)
        assertNull("a keyword chip only opens the tool", h?.insert)
    }

    @Test
    fun textEditingKeywordPreservesText() {
        val h = hit("edit")
        assertEquals(SmartSuggest.Kind.TOOL, h?.kind)
        assertEquals(ToolbarTool.TEXT_EDIT, h?.tool)
        assertEquals(0, h?.replaceSpan)
        assertNull("a keyword chip only opens the tool", h?.insert)
    }

    @Test
    fun keywordsOnlyFireOnTheWholeWord() {
        assertNull(hit("wikipedian"))
        assertEquals(ToolbarTool.WIKIPEDIA, hit("see wiki")?.tool)
    }

    @Test
    fun disabledToolsNeverOfferThemselves() {
        assertNull(hit("wiki", ctx.copy(enabledTools = listOf(ToolbarTool.EMOJI))))
    }

    @Test
    fun overridesReplaceTheDefaultsAndCanBeCleared() {
        val custom = SmartSuggest.withKeywords("", ToolbarTool.WIKIPEDIA, listOf("enc"))
        assertEquals(ToolbarTool.WIKIPEDIA, hit("enc", ctx.copy(keywordOverrides = custom))?.tool)
        assertNull(hit("wiki", ctx.copy(keywordOverrides = custom)))

        val silenced = SmartSuggest.withKeywords("", ToolbarTool.WIKIPEDIA, emptyList())
        assertNull(hit("wiki", ctx.copy(keywordOverrides = silenced)))
    }

    @Test
    fun aHanOrKanaKeywordCountsAtTheEndOfARun() {
        val h = hit("我的笔记", ctx)
        assertEquals(ToolbarTool.NOTES, h?.tool)
        assertEquals("笔记", h?.query)
        assertEquals("the keyword goes, the rest stays", 2, h?.replaceSpan)
        assertEquals(ToolbarTool.NOTES, hit("笔记", ctx)?.tool)
        assertEquals(ToolbarTool.NOTES, hit("このメモ", ctx)?.tool)
    }

    @Test
    fun theLongestKeywordAtTheEndOfARunWins() {
        assertEquals(ToolbarTool.IMAGE_SEARCH, hit("图片搜索", ctx)?.tool)
    }

    @Test
    fun aLatinKeywordStillHasToBeTheWholeWord() {
        assertNull(hit("keynote", ctx))
    }

    @Test
    fun writingBackTheDefaultsDropsTheOverride() {
        val defaults = SmartSuggest.defaultKeywords.getValue(ToolbarTool.WIKIPEDIA)
        val encoded = SmartSuggest.withKeywords("", ToolbarTool.WIKIPEDIA, defaults)
        assertEquals("", encoded)
    }

    @Test
    fun defaultKeywordsFollowTheScriptsTheUserTypes() {
        val none = SmartSuggest.KeywordScripts()
        assertEquals(listOf("translate"), SmartSuggest.defaultKeywordsFor(ToolbarTool.TRANSLATE, none))
        assertEquals(
            listOf("translate", "번역"),
            SmartSuggest.defaultKeywordsFor(ToolbarTool.TRANSLATE, SmartSuggest.KeywordScripts(hangul = true)),
        )
        val japanese = SmartSuggest.KeywordScripts(han = true, kana = true)
        assertTrue("QRコード" in SmartSuggest.defaultKeywordsFor(ToolbarTool.QR_GEN, japanese))
        assertTrue("큐알코드" !in SmartSuggest.defaultKeywordsFor(ToolbarTool.QR_GEN, japanese))
    }

    @Test
    fun aKeywordInAScriptNobodyTypesOffersNothing() {
        val latin = ctx.copy(keywordScripts = SmartSuggest.KeywordScripts())
        assertNull(hit("笔记", latin))
        assertNull(hit("我的笔记", latin))
        assertEquals(ToolbarTool.NOTES, hit("notes", latin)?.tool)
    }

    @Test
    fun writingBackTheShownDefaultsDropsTheOverride() {
        val none = SmartSuggest.KeywordScripts()
        val shown = SmartSuggest.defaultKeywordsFor(ToolbarTool.WIKIPEDIA, none)
        assertEquals("", SmartSuggest.withKeywords("", ToolbarTool.WIKIPEDIA, shown, none))
    }

    // ---- keyword case sensitivity ----

    @Test
    fun keywordsIgnoreCapitalsUntilAToolAsksForThem() {
        assertEquals(ToolbarTool.WIKIPEDIA, hit("Wiki")?.tool)
        assertEquals(ToolbarTool.WIKIPEDIA, hit("WIKI")?.tool)
    }

    @Test
    fun aCaseSensitiveToolOnlyAnswersToItsOwnSpelling() {
        val words = SmartSuggest.withKeywords("", ToolbarTool.WIKIPEDIA, listOf("Wiki"))
        val exact = SmartSuggest.encodeCaseSensitive(setOf(ToolbarTool.WIKIPEDIA))
        val context = ctx.copy(keywordOverrides = words, caseSensitiveKeywords = exact)
        assertEquals(ToolbarTool.WIKIPEDIA, hit("Wiki", context)?.tool)
        assertNull("lower case must not match a case-sensitive keyword", hit("wiki", context))
        assertNull("upper case must not match either", hit("WIKI", context))
    }

    @Test
    fun keywordsKeepTheCapitalsTheyWereSavedWith() {
        val encoded = SmartSuggest.withKeywords("", ToolbarTool.WIKIPEDIA, listOf("Wiki", "ENC"))
        assertEquals(listOf("Wiki", "ENC"), SmartSuggest.keywordsFor(ToolbarTool.WIKIPEDIA, encoded))
    }

    @Test
    fun caseSensitivityIsPerToolAndReversible() {
        val on = SmartSuggest.withCaseSensitive("", ToolbarTool.AI, sensitive = true)
        assertTrue(SmartSuggest.caseSensitiveKeyword(ToolbarTool.AI, on))
        assertFalse(SmartSuggest.caseSensitiveKeyword(ToolbarTool.WIKIPEDIA, on))

        val off = SmartSuggest.withCaseSensitive(on, ToolbarTool.AI, sensitive = false)
        assertEquals("", off)
    }

    // ---- gating and ordinary prose ----

    @Test
    fun eachKindCanBeTurnedOffOnItsOwn() {
        assertNull(hit("12*4", ctx.copy(calcEnabled = false)))
        assertNull(hit("150 usd", ctx.copy(currencyEnabled = false)))
        assertNull(hit("1 ft", ctx.copy(unitsEnabled = false)))
        assertNull(hit("wiki", ctx.copy(keywordsEnabled = false)))
    }

    @Test
    fun ordinaryTypingIsLeftAlone() {
        for (typed in listOf(
            "hello there", "see you at 5", "call me", "", "i have 2 cats",
            "version 1.2.3", "room 101", "he said so", "that that", "bye bye",
            "yesss", "hmm hmm",
        )) {
            assertNull("\"$typed\" should not raise a chip", hit(typed))
        }
    }

    // ---- spoken arithmetic ----

    @Test
    fun percentPhrasesComputeTheShare() {
        val of = hit("15% of 200")
        assertEquals(SmartSuggest.Kind.CALC, of?.kind)
        assertEquals("30", of?.result)
        assertEquals("15% of 200".length, of?.replaceSpan)
        assertEquals("30", hit("15% tip on 200")?.result)
        assertEquals("1200", hit("20% off 1500")?.result)
    }

    @Test
    fun splitPhrasesDivide() {
        assertEquals("1500", hit("split 4500 3 ways")?.result)
        assertEquals("1500", hit("split 4500 between 3")?.result)
        assertEquals("1500", hit("4500 split 3 ways")?.result)
        assertNull(hit("split 4500 0 ways"))
    }

    @Test
    fun calcPhraseOpensTheCalculatorWithAnEquivalentExpression() {
        val prefill = hit("15% of 200")?.prefill as? ToolPrefill.Calc
        assertEquals("15/100*200", prefill?.expression)
    }

    // ---- dates ----

    /** Monday, 10 August 2026. */
    private val monday = CalendarSystems.gregorianToJdn(2026, 8, 10)
    private val dateCtx = ctx.copy(todayJdn = monday)

    @Test
    fun datePhrasesResolveAgainstToday() {
        val h = hit("lets meet next friday", dateCtx)
        assertEquals(SmartSuggest.Kind.DATE, h?.kind)
        assertEquals("Fri, 14 Aug", h?.result)
        assertEquals("next friday (14 Aug)", h?.insert)
        assertEquals("next friday".length, h?.replaceSpan)
        assertEquals(ToolbarTool.CALENDAR, h?.tool)
        val prefill = h?.prefill as? ToolPrefill.Calendar
        assertEquals(2026, prefill?.year)
        assertEquals(8, prefill?.month)
        assertEquals(14, prefill?.day)
    }

    @Test
    fun tomorrowAnnotatesWithDayAndDate() {
        assertEquals("tomorrow (Tue 11 Aug)", hit("free tomorrow", dateCtx)?.insert)
    }

    @Test
    fun explicitDatesAnnotateTheWeekday() {
        assertEquals("aug 14 (Friday)", hit("lets do aug 14", dateCtx)?.insert)
    }

    // #1089: the user's own formats, and a hold stepping through them.
    @Test
    fun theUsersDateFormatIsShownAndWritten() {
        val iso = dateCtx.copy(dateFormats = listOf("yyyy-MM-dd", "d/M"))
        val first = hit("free tomorrow", iso)
        assertEquals("2026-08-11", first?.result)
        assertEquals("tomorrow (2026-08-11)", first?.insert)
        assertEquals(true, first?.moreFormats)
        assertEquals("tomorrow (11/8)", hit("free tomorrow", iso.copy(dateFormatStep = 1))?.insert)
        assertEquals("tomorrow (2026-08-11)", hit("free tomorrow", iso.copy(dateFormatStep = 2))?.insert)
    }

    @Test
    fun aDateFormatThatDoesNotReadKeepsTheChipsOwn() {
        val h = hit("free tomorrow", dateCtx.copy(dateFormats = listOf("yyyy-MM-dd ''q")))
        assertEquals("tomorrow (Tue 11 Aug)", h?.insert)
        assertEquals(false, h?.moreFormats)
    }

    @Test
    fun datesStayOffWithoutTodayOrTheirToggleOrTheTool() {
        assertNull(hit("free tomorrow"))
        assertNull(hit("free tomorrow", dateCtx.copy(dateChips = false)))
        assertNull(
            hit("free tomorrow", dateCtx.copy(enabledTools = ToolbarTool.entries - ToolbarTool.CALENDAR)),
        )
    }

    @Test
    fun sumsStillOutrankDates() {
        // "12/4" is a division (or a fraction) before it is ever a date.
        assertEquals(SmartSuggest.Kind.CALC, hit("12/4", dateCtx)?.kind)
    }

    // ---- lookups ----

    @Test
    fun defineOffersTheDictionaryWithTheWord() {
        val h = hit("define serendipity")
        assertEquals(SmartSuggest.Kind.LOOKUP, h?.kind)
        assertEquals(ToolbarTool.DICTIONARY, h?.tool)
        assertEquals("serendipity", h?.query)
        assertEquals(ToolPrefill.Lookup("serendipity"), h?.prefill)
        assertEquals(0, h?.replaceSpan)
        assertEquals("ubiquitous", hit("what does ubiquitous mean")?.query)
    }

    @Test
    fun whoIsOffersWikipediaWithTheTerm() {
        val h = hit("who is nikola tesla")
        assertEquals(ToolbarTool.WIKIPEDIA, h?.tool)
        assertEquals("nikola tesla", h?.query)
        assertEquals("who was napoleon?", "napoleon", hit("who was napoleon?")?.query)
    }

    @Test
    fun halfSaidQuestionsWaitForTheNoun() {
        assertNull(hit("what is the"))
        assertNull(hit("what is it"))
    }

    // ---- intents ----

    @Test
    fun sayingItInAnotherLanguageHintsTheTranslator() {
        val h = hit("how do you say")
        assertEquals(SmartSuggest.Kind.INTENT, h?.kind)
        assertEquals(ToolbarTool.TRANSLATE, h?.tool)
        assertEquals(0, h?.replaceSpan)
        assertEquals(ToolbarTool.TRANSLATE, hit("in spanish")?.tool)
    }

    @Test
    fun celebrationsOfferAGifSearch() {
        val h = hit("happy birthday")
        assertEquals(SmartSuggest.Kind.INTENT, h?.kind)
        assertEquals(ToolbarTool.GIF, h?.tool)
        assertEquals(ToolPrefill.Gif("happy birthday"), h?.prefill)
        // Trailing punctuation and emoji do not hide the phrase.
        assertEquals(ToolPrefill.Gif("congratulations"), hit("congrats!! 🎉")?.prefill)
        // Bengali greetings search in English, where the GIF catalogs live.
        assertEquals(ToolPrefill.Gif("eid mubarak"), hit("ঈদ মোবারক")?.prefill)
    }

    @Test
    fun gifsFallBackToStickersAndRespectTheirToggle() {
        val noGif = ctx.copy(enabledTools = ToolbarTool.entries - ToolbarTool.GIF)
        assertEquals(ToolbarTool.STICKER, hit("happy birthday", noGif)?.tool)
        assertNull(hit("happy birthday", ctx.copy(gifChips = false)))
    }

    @Test
    fun intentAndLookupFamiliesCanBeTurnedOff() {
        assertNull(hit("how do you say", ctx.copy(intentChips = false)))
        assertNull(hit("define serendipity", ctx.copy(lookupChips = false)))
    }

    @Test
    fun intentChipsRespectTheToolBeingEnabled() {
        val noTranslate = ctx.copy(enabledTools = ToolbarTool.entries - ToolbarTool.TRANSLATE)
        assertNull(hit("how do you say", noTranslate))
    }

    @Test
    fun wordsBeforeAPlaceOfferTheLocationTool() {
        // #350: the chip opens the tool and keeps the words.
        for (text in listOf("I'm at ", "I’m at", "sending my location", "here is my current location:", "this is where I am")) {
            val h = hit(text)
            assertEquals(text, SmartSuggest.Kind.INTENT, h?.kind)
            assertEquals(text, ToolbarTool.LOCATION, h?.tool)
            assertEquals(text, 0, h?.replaceSpan)
        }
        // A word that only ends the same way is not the phrase.
        assertNull(hit("whim at"))
        assertNull(hit("I'm at", ctx.copy(enabledTools = ToolbarTool.entries - ToolbarTool.LOCATION)))
    }

    // ---- repeated text ----

    @Test
    fun theSameTextThreeTimesOffersTheRepeatTool() {
        val h = hit("no no no")
        assertEquals(SmartSuggest.Kind.REPEAT, h?.kind)
        assertEquals(ToolbarTool.TEXT_REPEAT, h?.tool)
        assertEquals("no", h?.query)
        assertEquals("3", h?.result)
        assertNull(h?.insert)
        // The text stays; the tool decides what happens to the copies.
        assertEquals(0, h?.replaceSpan)
        assertEquals(ToolPrefill.TextRepeat("no", " ", 3, 8), h?.prefill)
        // The count follows the typing, and so does the separator.
        assertEquals("4", hit("no no no no ")?.result)
        assertEquals(ToolPrefill.TextRepeat("ok", "\n", 3, 8), hit("ok\nok\nok")?.prefill)
        assertEquals(ToolPrefill.TextRepeat("ha", "", 3, 6), hit("hahaha")?.prefill)
        assertEquals("😂", hit("😂 😂 😂")?.query)
    }

    @Test
    fun repeatsStayQuietForShortRunsAndStretchedGlyphs() {
        for (typed in listOf("no no", "haha", "!!!!!!", "😂😂😂", "aaaaaa", "no no no x", "xhahaha")) {
            assertNull("\"$typed\" should not raise a repeat chip", hit(typed))
        }
        // The threshold is a setting.
        assertEquals(SmartSuggest.Kind.REPEAT, hit("no no", ctx.copy(repeatAfter = 2))?.kind)
        assertNull(hit("no no no", ctx.copy(repeatAfter = 4)))
    }

    @Test
    fun repeatsRespectTheirSwitchesAndRetire() {
        assertNull(hit("no no no", ctx.copy(repeatChips = false)))
        assertNull(hit("no no no", ctx.copy(enabledTools = ToolbarTool.entries - ToolbarTool.TEXT_REPEAT)))
        assertNull(hit("No No No", ctx.copy(repeatRetired = setOf("no"))))
        assertEquals(SmartSuggest.Kind.REPEAT, hit("ok ok ok", ctx.copy(repeatRetired = setOf("no")))?.kind)
    }

    @Test
    fun repeatsLoseToKeywordsAndWinOverNames() {
        // "wiki wiki wiki" is still a keyword being typed.
        assertEquals(SmartSuggest.Kind.TOOL, hit("wiki wiki wiki")?.kind)
        assertEquals(SmartSuggest.Kind.REPEAT, hit("Mom Mom Mom")?.kind)
    }

    @Test
    fun aCutOffWindowDoesNotCountItsFirstCopy() {
        // Sixteen copies fill the 48-char window exactly; one more character in
        // front cuts the window inside the run, and the copy at its edge is doubted.
        val copies = "no ".repeat(16)
        assertEquals("16", hit(copies)?.result)
        assertEquals("15", hit("x$copies")?.result)
    }

    // ---- the tools behind each family (#176) ----

    /** A trigger per family, with the context its chip shows in while every tool is on. */
    private fun familyTrigger(family: SmartSuggest.Family): Pair<String, SmartSuggest.Context> = when (family) {
        SmartSuggest.Family.CALC -> "12*4" to ctx
        SmartSuggest.Family.NUMBERS -> "1234567" to ctx
        SmartSuggest.Family.DATES -> "free tomorrow" to dateCtx
        SmartSuggest.Family.LOOKUPS -> "define serendipity" to ctx
        SmartSuggest.Family.TRANSLATE -> "how do you say" to ctx
        SmartSuggest.Family.GIFS -> "happy birthday" to ctx
        SmartSuggest.Family.REPEATS -> "no no no" to ctx
    }

    @Test
    fun everyFamilyNamesTheToolsItsDetectorNeeds() {
        // The settings banner trusts toolsFor; a detector that checks another
        // tool would make it tell the user to turn on the wrong one.
        for (family in SmartSuggest.Family.entries) {
            val (text, on) = familyTrigger(family)
            assertNotNull("$family: no chip for \"$text\" with every tool on", hit(text, on))
            val off = on.copy(enabledTools = ToolbarTool.entries - SmartSuggest.toolsFor(family).flatten().toSet())
            if (SmartSuggest.answersWithoutTool(family)) {
                assertNotNull("$family: an answer chip types without its tool", hit(text, off))
            } else {
                assertNull("$family: chip still shows with its tools off", hit(text, off))
            }
        }
    }

    @Test
    fun missingToolsNamesOneToolPerJobNothingCanDo() {
        val all = ToolbarTool.entries
        assertEquals(emptyList<ToolbarTool>(), SmartSuggest.missingTools(SmartSuggest.Family.LOOKUPS, all))
        assertEquals(
            listOf(ToolbarTool.WIKIPEDIA),
            SmartSuggest.missingTools(SmartSuggest.Family.LOOKUPS, all - ToolbarTool.WIKIPEDIA),
        )
        // Stickers still take a celebration, so GIFs off on its own is fine.
        assertEquals(emptyList<ToolbarTool>(), SmartSuggest.missingTools(SmartSuggest.Family.GIFS, all - ToolbarTool.GIF))
        val neither = all - ToolbarTool.GIF - ToolbarTool.STICKER
        assertEquals(listOf(ToolbarTool.GIF), SmartSuggest.missingTools(SmartSuggest.Family.GIFS, neither))
        // A tool the build cannot turn on gives way to the next one in its job.
        assertEquals(
            listOf(ToolbarTool.STICKER),
            SmartSuggest.missingTools(SmartSuggest.Family.GIFS, neither, canTurnOn = { it != ToolbarTool.GIF }),
        )
    }

    // ---- number grouping ----

    private val bengaliDigits = "\u09E6\u09E7\u09E8\u09E9\u09EA\u09EB\u09EC\u09ED\u09EE\u09EF"

    @Test
    fun longNumbersAreOfferedGrouped() {
        val h = hit("1234567")
        assertEquals(SmartSuggest.Kind.NUMBER, h?.kind)
        assertEquals("1234567", h?.query)
        assertEquals("1,234,567", h?.result)
        assertEquals("1,234,567", h?.insert)
        assertEquals(7, h?.replaceSpan)
    }

    @Test
    fun groupingFollowsTheLanguageAndTheSetting() {
        val bangla = ctx.copy(numberLocale = "bn-BD")
        assertEquals("12,34,567", hit("1234567", bangla)?.result)
        assertEquals("1,00,000", hit("100000", bangla)?.result)
        // An explicit choice wins over the language either way round.
        assertEquals(
            "1,234,567",
            hit("1234567", bangla.copy(numberGrouping = NumberGrouping.WESTERN))?.result,
        )
        assertEquals(
            "12,34,567",
            hit("1234567", ctx.copy(numberGrouping = NumberGrouping.SOUTH_ASIAN))?.result,
        )
    }

    @Test
    fun theNumberSitsInsideASentence() {
        val h = hit("it cost me 1234567")
        assertEquals("1,234,567", h?.result)
        assertEquals(7, h?.replaceSpan)
    }

    @Test
    fun aDecimalPointCarriesItsFractionThrough() {
        val h = hit("1234567.89")
        assertEquals("1234567.89", h?.query)
        assertEquals("1,234,567.89", h?.result)
        assertEquals("1234567.89".length, h?.replaceSpan)
        assertEquals(ToolPrefill.Calc("1234567.89"), h?.prefill)
    }

    @Test
    fun shapesThatAreNotQuantitiesRaiseNothing() {
        for (typed in listOf(
            // Too short to be worth an offer, and years live here.
            "1234", "2025",
            // Identifiers wear a leading zero.
            "01712345678", "00012345",
            // Glued to something that changes what the digits mean.
            "abc12345", "v1.23456", "555-12345", "#1234567", "+8801712345",
            // A number that is already grouped.
            "1,234,567",
            // Long enough to be an account or a card, not an amount.
            "1234567890123456",
            // The digits are a fraction, not a quantity.
            "3.14159265",
        )) {
            assertNull("\"$typed\" should raise no number chip", hit(typed))
        }
        // A slash between numbers is a division the calculator already
        // answers; either way it is never read as one long number.
        assertEquals(SmartSuggest.Kind.CALC, hit("12/34567")?.kind)
    }

    @Test
    fun aMeaningfulNumberBeatsALongOne() {
        // A sum reads the same digits and says more than the plain number.
        assertEquals(SmartSuggest.Kind.CALC, hit("1234567*2")?.kind)
    }

    @Test
    fun theAnswerKeepsTheDigitsThatWereTyped() {
        val bangla = ctx.copy(numberLocale = "bn-BD", numberDigits = bengaliDigits)
        assertEquals(
            "\u09E7\u09E8,\u09E9\u09EA,\u09EB\u09EC\u09ED",
            hit("\u09E7\u09E8\u09E9\u09EA\u09EB\u09EC\u09ED", bangla)?.result,
        )
        // The same keyboard commits ASCII in a numeric field; the chip follows
        // what was typed rather than what the language would draw.
        assertEquals("12,34,567", hit("1234567", bangla)?.result)
    }

    @Test
    fun numberChipsCanBeTurnedOff() {
        assertNull(hit("1234567", ctx.copy(numberChips = false)))
    }
}

// ---- vocabulary nudges ----

class SmartSuggestVocabTest {

    private val abhor = com.wasimaster.wmkeyboard.core.vocab.VocabWord(
        word = "abhor",
        forms = listOf("abhors", "abhorred", "abhorring"),
        triggers = listOf(com.wasimaster.wmkeyboard.core.vocab.VocabTrigger("hate", listOf("hated", "hates", "hating"), 2.7)),
    )
    private val laconic = com.wasimaster.wmkeyboard.core.vocab.VocabWord(
        word = "laconic",
        triggers = listOf(com.wasimaster.wmkeyboard.core.vocab.VocabTrigger("brief", emptyList(), 0.8)),
    )
    private val index = com.wasimaster.wmkeyboard.core.vocab.VocabIndex.build(
        listOf(
            com.wasimaster.wmkeyboard.core.vocab.VocabPack(
                com.wasimaster.wmkeyboard.core.vocab.VocabPackMeta(id = "ws1", name = "Word Smart 1"),
                listOf(abhor, laconic),
            ),
        ),
    )

    private val ctx = SmartSuggest.Context(
        calcEnabled = false,
        dateChips = false,
        enabledTools = ToolbarTool.entries,
        vocab = index,
    )

    private fun hit(text: String, context: SmartSuggest.Context = ctx) = SmartSuggest.detect(text, context)

    @Test
    fun plainWordOffersTheStrongerOne() {
        val h = hit("I really hate")
        assertEquals(SmartSuggest.Kind.VOCAB, h?.kind)
        assertEquals("hate", h?.query)
        assertEquals("abhor", h?.result)
        assertEquals("abhor", h?.insert)
        assertEquals(4, h?.replaceSpan)
        assertEquals(ToolPrefill.Vocab("abhor"), h?.prefill)
        assertEquals(ToolbarTool.VOCABULARY, h?.tool)
    }

    @Test
    fun chipSurvivesTheTrailingSeparators() {
        assertEquals("abhor ", hit("I hate ")?.insert)
        assertEquals(5, hit("I hate ")?.replaceSpan)
        assertEquals("abhor. ", hit("I hate. ")?.insert)
        assertNull("a new word began", hit("I hate. I"))
        assertNull(hit("I hate.  "))
    }

    @Test
    fun inflectionsAndCaseFollowTheTypedWord() {
        assertEquals("abhorred", hit("she hated")?.result)
        assertEquals("abhors", hit("he hates")?.result)
        assertEquals("Abhor", hit("Hate")?.result)
        assertEquals("Abhorring", hit("Hating")?.result)
    }

    @Test
    fun vocabularyWordItselfOpensOnly() {
        val h = hit("I abhor")
        assertEquals(SmartSuggest.Kind.VOCAB, h?.kind)
        assertNull(h?.result)
        assertNull(h?.insert)
        assertEquals(0, h?.replaceSpan)
        assertEquals(ToolPrefill.Vocab("abhor"), h?.prefill)
        assertEquals(ToolPrefill.Vocab("abhor"), hit("she abhorred")?.prefill)
        assertNull(hit("I abhor", ctx.copy(vocabSelfChips = false)))
    }

    @Test
    fun scopeAndRetirementFilter() {
        val learnt = ctx.copy(vocabLearnt = { it == "abhor" })
        assertNull("learnt words stop nudging", hit("hate", learnt))
        assertNotNull(hit("hate", learnt.copy(vocabScope = com.wasimaster.wmkeyboard.core.vocab.VocabNudgeScope.ALL)))
        assertNotNull(hit("hate", learnt.copy(vocabScope = com.wasimaster.wmkeyboard.core.vocab.VocabNudgeScope.LEARNT_ONLY)))
        assertNull(hit("brief", ctx.copy(vocabScope = com.wasimaster.wmkeyboard.core.vocab.VocabNudgeScope.LEARNT_ONLY)))
        assertNull(hit("hate", ctx.copy(vocabRetired = setOf("hate"))))
        assertNull(hit("hate", ctx.copy(vocabChips = false)))
        assertNull(hit("hate", ctx.copy(vocab = null)))
        assertNull(hit("hate", ctx.copy(enabledTools = ToolbarTool.entries - ToolbarTool.VOCABULARY)))
    }

    @Test
    fun glossesInYourLanguagesNudgeTheEnglishWord() {
        val glossed = abhor.copy(
            translations = mapOf(
                "bn" to com.wasimaster.wmkeyboard.core.vocab.VocabTranslation(
                    w = listOf("ঘৃণা করা", "ঘৃণা"),
                    r = listOf("ghrina kora", "ghrina"),
                ),
            ),
        )
        val glossIndex = com.wasimaster.wmkeyboard.core.vocab.VocabIndex.build(
            listOf(com.wasimaster.wmkeyboard.core.vocab.VocabPack(com.wasimaster.wmkeyboard.core.vocab.VocabPackMeta(id = "ws1"), listOf(glossed))),
            translationCodes = listOf("bn"),
        )
        val bengali = ctx.copy(vocab = glossIndex)
        assertEquals("abhor", hit("আমি ঘৃণা", bengali)?.result)
        assertEquals("ঘৃণা", hit("আমি ঘৃণা ", bengali)?.query)
        // The romanisation as typed on a phonetic layout, and the whole phrase.
        assertEquals("abhor", hit("ami ghrina", bengali)?.result)
        assertEquals("ঘৃণা করা", hit("আমি ঘৃণা করা.", bengali)?.query)
        assertEquals(ToolPrefill.Vocab("abhor"), hit("ami ghrina kora", bengali)?.prefill)
        // Every sensitivity lets a gloss through; a retired gloss does not.
        assertNotNull(hit("ghrina", bengali.copy(vocabMinGap = 2.0)))
        assertNull(hit("ghrina", bengali.copy(vocabRetired = setOf("ghrina"))))
        // Without the language asked for, the gloss is not a trigger.
        assertNull(hit("ami ghrina"))
    }

    @Test
    fun sensitivityThresholdsTheGap() {
        assertNotNull(hit("brief"))
        assertNull(hit("brief", ctx.copy(vocabMinGap = 1.0)))
        assertNotNull(hit("hate", ctx.copy(vocabMinGap = 2.0)))
    }

    @Test
    fun explicitTriggersOutrankTheNudge() {
        assertEquals(SmartSuggest.Kind.LOOKUP, hit("define hate")?.kind)
        assertEquals(SmartSuggest.Kind.TOOL, hit("vocab")?.kind)
        assertEquals(ToolbarTool.VOCABULARY, hit("vocabulary")?.tool)
        // "level" is a tool keyword and would also be a trigger if a pack listed it.
        val levelIndex = com.wasimaster.wmkeyboard.core.vocab.VocabIndex.build(
            listOf(
                com.wasimaster.wmkeyboard.core.vocab.VocabPack(
                    com.wasimaster.wmkeyboard.core.vocab.VocabPackMeta(id = "p"),
                    listOf(
                        com.wasimaster.wmkeyboard.core.vocab.VocabWord(
                            "equanimity",
                            triggers = listOf(com.wasimaster.wmkeyboard.core.vocab.VocabTrigger("level", emptyList(), 3.0)),
                        ),
                    ),
                ),
            ),
        )
        assertEquals(SmartSuggest.Kind.TOOL, hit("level", ctx.copy(vocab = levelIndex))?.kind)
    }
}
