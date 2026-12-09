package com.phonekey.core.keyboard

import com.phonekey.core.Dubeolsik
import com.phonekey.core.hid.UsKeyboard

enum class KeyKind {
    /** Types a character: letters, digits, symbols. */
    CHAR,
    MODIFIER,

    /** Any other key the receiver gets: Esc, arrows, F-keys, Enter, Space, … */
    FUNCTION,

    /** Sends 한/영 and switches the labels between jamo and Latin. */
    HAN_ENG,

    /** App-only keys that send nothing. */
    FN_TOGGLE,

    /** Shows another page of the same keyboard: [KeyDef.page] is the page to show. */
    PAGE,

    /** Empty space that offsets a row, as on a phone keyboard's middle row. */
    SPACER,
}

data class KeyDef(
    val label: String,
    /** HID usage; 0 for app-only keys. */
    val code: Int,
    /** In key units; a letter key is 1. */
    val width: Float = 1f,
    val kind: KeyKind = KeyKind.FUNCTION,
    val shiftLabel: String? = null,
    val jamo: Char? = null,
    val shiftJamo: Char? = null,
    /** Modifiers this key always sends, e.g. Shift for a "@" key on a symbols page. */
    val modifiers: Int = 0,
    /** For [KeyKind.PAGE] keys: the page they show (0 is letters). */
    val page: Int = 0,
    /** A small second label, e.g. "Home" under a keypad 7. */
    val hint: String? = null,
) {
    /** This key's bit in the report's modifier byte, or 0. */
    val modifierBit: Int get() = if (code in 0xE0..0xE7) 1 shl (code - 0xE0) else 0
}

/** A key and its place on the layout's grid, in key units. */
data class PlacedKey(val key: KeyDef, val x: Float, val y: Float, val width: Float = key.width, val height: Float = 1f)

/**
 * Keys on a key-unit grid. Most layouts are rows (short rows pushed right when [alignEnd]); a
 * [free] layout places each key itself, for keys taller than a row like a keypad's + and Enter.
 */
class KeyLayout private constructor(
    val rows: List<List<KeyDef>>,
    val alignEnd: Boolean,
    private val free: List<PlacedKey>?,
) {
    constructor(rows: List<List<KeyDef>>, alignEnd: Boolean = false) : this(rows, alignEnd, null)

    val maxUnits: Float = free?.maxOf { it.x + it.width } ?: rows.maxOf { row -> row.sumOf { it.width.toDouble() }.toFloat() }
    val heightUnits: Float = free?.maxOf { it.y + it.height } ?: rows.size.toFloat()

    /** Every key where it's drawn. */
    val placed: List<PlacedKey> = free ?: rows.flatMapIndexed { i, row ->
        var x = if (alignEnd) maxUnits - row.sumOf { it.width.toDouble() }.toFloat() else 0f
        row.map { key -> PlacedKey(key, x, i.toFloat()).also { x += key.width } }
    }

    companion object {
        private const val EPSILON = 0.01f

        fun free(keys: List<PlacedKey>) = KeyLayout(emptyList(), false, keys)
    }

    /**
     * Cuts every row at its middle for a split keyboard. A key across the middle goes to the side
     * holding more of it (the right on a tie, so Y and B stay right); Space is cut in two instead.
     */
    fun split(): Pair<KeyLayout, KeyLayout> {
        val left = ArrayList<List<KeyDef>>()
        val right = ArrayList<List<KeyDef>>()
        for (row in rows) {
            val half = row.sumOf { it.width.toDouble() }.toFloat() / 2
            val l = ArrayList<KeyDef>()
            val r = ArrayList<KeyDef>()
            var x = 0f
            for (key in row) {
                val end = x + key.width
                when {
                    end <= half + EPSILON -> l += key
                    x >= half - EPSILON -> r += key
                    key.code == UsKeyboard.SPACE -> {
                        l += key.copy(width = half - x)
                        r += key.copy(width = end - half)
                    }
                    half - x > end - half -> l += key
                    else -> r += key
                }
                x = end
            }
            left += l
            right += r
        }
        return KeyLayout(left) to KeyLayout(right, alignEnd = true)
    }

    /** The same keys for a Mac: Option and Command take Win's and Alt's places, as on Apple keyboards. */
    fun forMac(): KeyLayout {
        fun mac(key: KeyDef) = when (key.code) {
            UsKeyboard.LEFT_CTRL -> key.copy(label = "⌃")
            UsKeyboard.LEFT_GUI -> key.copy(label = "⌥", code = UsKeyboard.LEFT_ALT)
            UsKeyboard.LEFT_ALT -> key.copy(label = "⌘", code = UsKeyboard.LEFT_GUI)
            else -> key
        }
        return if (free != null) {
            free(free.map { it.copy(key = mac(it.key)) })
        } else {
            KeyLayout(rows.map { row -> row.map(::mac) }, alignEnd)
        }
    }

}

object KeyLayouts {
    private fun letter(c: Char): KeyDef {
        val jamo = Dubeolsik.jamoFor(c)
        val shifted = Dubeolsik.jamoFor(c.uppercaseChar())
        return KeyDef(
            c.uppercase(), UsKeyboard.forChar(c)!!.code, kind = KeyKind.CHAR,
            jamo = jamo, shiftJamo = shifted.takeIf { it != jamo },
        )
    }

    private fun symbol(plain: Char, shifted: Char, width: Float = 1f) =
        KeyDef(plain.toString(), UsKeyboard.forChar(plain)!!.code, width, KeyKind.CHAR, shiftLabel = shifted.toString())

    /** A key that types [c] by itself, with Shift if the US layout needs it ("@" is Shift+2). */
    private fun direct(c: Char): KeyDef {
        val usage = UsKeyboard.forChar(c)!!
        return KeyDef(c.toString(), usage.code, kind = KeyKind.CHAR, modifiers = usage.modifiers)
    }

    private fun directs(s: String) = s.map(::direct)

    private fun key(label: String, code: Int, width: Float = 1f) = KeyDef(label, code, width)

    private fun mod(label: String, code: Int, width: Float = 1f) = KeyDef(label, code, width, KeyKind.MODIFIER)

    private fun hanEng(width: Float = 1f) = KeyDef("한/영", UsKeyboard.LANG1, width, KeyKind.HAN_ENG)

    private fun spacer(width: Float) = KeyDef("", 0, width, KeyKind.SPACER)

    private fun page(label: String, page: Int, width: Float) = KeyDef(label, 0, width, KeyKind.PAGE, page = page)

    private fun space(width: Float) = key("", UsKeyboard.SPACE, width)

    private fun letters(s: String) = s.map(::letter)

    private val digits = "1234567890".zip("!@#$%^&*()").map { (d, s) -> symbol(d, s) }
    private val fKeys = (1..12).map { key("F$it", UsKeyboard.F1 + it - 1) }
    private val arrowsRow = listOf(key("←", UsKeyboard.LEFT), key("↓", UsKeyboard.DOWN), key("→", UsKeyboard.RIGHT))
    private val fnToggle = KeyDef("Fn", 0, kind = KeyKind.FN_TOGGLE)

    /** Arrow keys sent while sliding on the space bar. */
    fun arrow(code: Int): KeyDef = key(
        when (code) {
            UsKeyboard.LEFT -> "←"
            UsKeyboard.RIGHT -> "→"
            UsKeyboard.UP -> "↑"
            else -> "↓"
        },
        code,
    )

    // --- Landscape ---

    /** A 15-unit PC layout with a function row. */
    val FULL = KeyLayout(
        listOf(
            listOf(key("Esc", UsKeyboard.ESCAPE)) + fKeys + listOf(key("Ins", UsKeyboard.INSERT), key("Del", UsKeyboard.DELETE)),
            listOf(symbol('`', '~')) + digits + listOf(symbol('-', '_'), symbol('=', '+'), key("⌫", UsKeyboard.BACKSPACE, 2f)),
            listOf(key("Tab", UsKeyboard.TAB, 1.5f)) + letters("qwertyuiop") +
                listOf(symbol('[', '{'), symbol(']', '}'), symbol('\\', '|', 1.5f)),
            listOf(key("Caps", UsKeyboard.CAPS_LOCK, 1.75f)) + letters("asdfghjkl") +
                listOf(symbol(';', ':'), symbol('\'', '"'), key("Enter", UsKeyboard.ENTER, 2.25f)),
            listOf(mod("Shift", UsKeyboard.LEFT_SHIFT, 2.25f)) + letters("zxcvbnm") +
                listOf(symbol(',', '<'), symbol('.', '>'), symbol('/', '?'), key("↑", UsKeyboard.UP), mod("Shift", UsKeyboard.RIGHT_SHIFT, 1.75f)),
            listOf(
                mod("Ctrl", UsKeyboard.LEFT_CTRL, 1.25f), mod("Win", UsKeyboard.LEFT_GUI), mod("Alt", UsKeyboard.LEFT_ALT, 1.25f),
                space(6f), hanEng(1.5f), key("한자", UsKeyboard.LANG2),
            ) + arrowsRow,
        ),
    )

    /** [FULL] split for a trackpad in the middle, function row included. */
    val SPLIT_LEFT = KeyLayout(
        listOf(
            listOf(key("Esc", UsKeyboard.ESCAPE)) + fKeys.take(5),
            listOf(symbol('`', '~')) + digits.take(5),
            listOf(key("Tab", UsKeyboard.TAB, 1.5f)) + letters("qwert"),
            listOf(key("Caps", UsKeyboard.CAPS_LOCK, 1.75f)) + letters("asdfg"),
            listOf(mod("Shift", UsKeyboard.LEFT_SHIFT, 2.25f)) + letters("zxcvb"),
            listOf(mod("Ctrl", UsKeyboard.LEFT_CTRL, 1.25f), mod("Win", UsKeyboard.LEFT_GUI), mod("Alt", UsKeyboard.LEFT_ALT, 1.25f), space(3.75f)),
        ),
    )

    val SPLIT_RIGHT = KeyLayout(
        listOf(
            fKeys.drop(5) + key("Del", UsKeyboard.DELETE, 1.75f),
            digits.drop(5) + listOf(symbol('-', '_'), symbol('=', '+'), key("⌫", UsKeyboard.BACKSPACE, 1.75f)),
            letters("yuiop") + listOf(symbol('[', '{'), symbol(']', '}'), symbol('\\', '|', 1.25f)),
            letters("hjkl") + listOf(symbol(';', ':'), symbol('\'', '"'), key("Enter", UsKeyboard.ENTER, 1.75f)),
            letters("nm") + listOf(symbol(',', '<'), symbol('.', '>'), symbol('/', '?'), key("↑", UsKeyboard.UP), mod("Shift", UsKeyboard.RIGHT_SHIFT, 1.25f)),
            listOf(space(2.25f), hanEng(1.25f)) + arrowsRow + key("한자", UsKeyboard.LANG2),
        ),
        alignEnd = true,
    )

    /** A phone-style keyboard with a number row; page 1 is [PHONE_SYMBOLS]. 11 units wide. */
    val PHONE_LETTERS = KeyLayout(
        listOf(
            listOf(key("Esc", UsKeyboard.ESCAPE)) + digits,
            letters("qwertyuiop") + key("⌫", UsKeyboard.BACKSPACE),
            listOf(spacer(0.5f)) + letters("asdfghjkl") + key("Enter", UsKeyboard.ENTER, 1.5f),
            listOf(mod("Shift", UsKeyboard.LEFT_SHIFT)) + letters("zxcvbnm") +
                listOf(symbol(',', '<'), symbol('.', '>'), mod("Shift", UsKeyboard.RIGHT_SHIFT)),
            phoneBottom(page("?123", 1, 1.25f)),
        ),
    )

    /** Every ASCII symbol plus navigation keys. */
    val PHONE_SYMBOLS = KeyLayout(
        listOf(
            listOf(key("Tab", UsKeyboard.TAB)) + directs("`~!@#$%^&*"),
            directs("()-_=+[]{}") + key("⌫", UsKeyboard.BACKSPACE),
            directs("\\|;:'\"<>/?") + key("Enter", UsKeyboard.ENTER),
            listOf(mod("Shift", UsKeyboard.LEFT_SHIFT)) + directs(",.") + listOf(
                key("Home", UsKeyboard.HOME), key("End", UsKeyboard.END), key("PgUp", UsKeyboard.PAGE_UP),
                key("PgDn", UsKeyboard.PAGE_DOWN), key("Ins", UsKeyboard.INSERT), key("Del", UsKeyboard.DELETE),
                key("PrtSc", UsKeyboard.PRINT_SCREEN), key("Esc", UsKeyboard.ESCAPE),
            ),
            phoneBottom(page("ABC", 0, 1.25f)),
        ),
    )

    /** The phone keyboards' bottom row: modifiers on the left, 한/영 at the right end; arrows are on Fn. */
    private fun phoneBottom(pageKey: KeyDef) = listOf(
        pageKey, mod("Ctrl", UsKeyboard.LEFT_CTRL), mod("Win", UsKeyboard.LEFT_GUI), mod("Alt", UsKeyboard.LEFT_ALT),
        space(5f), hanEng(1.75f),
    )

    val SPLIT_PHONE_LETTERS = PHONE_LETTERS.split()
    val SPLIT_PHONE_SYMBOLS = PHONE_SYMBOLS.split()

    /**
     * What Fn shows in landscape, on every layout: modifiers and F-keys on the left, then the
     * navigation block and a keypad, like the right side of a full-size PC keyboard.
     */
    private val functionLeft: List<PlacedKey> = buildList {
        val row = 5 / 4f // four rows in the height the right side fits five into
        listOf(key("Esc", UsKeyboard.ESCAPE), key("Tab", UsKeyboard.TAB), mod("Shift", UsKeyboard.LEFT_SHIFT), mod("Ctrl", UsKeyboard.LEFT_CTRL))
            .forEachIndexed { i, k -> add(PlacedKey(k, 0f, i * row, 1.25f, row)) }
        fKeys.chunked(4).forEachIndexed { r, keys -> keys.forEachIndexed { c, k -> add(PlacedKey(k, 1.25f + c, r * row, 1f, row)) } }
        listOf(mod("Win", UsKeyboard.LEFT_GUI), mod("Alt", UsKeyboard.LEFT_ALT), key("한자", UsKeyboard.LANG2), space(1f))
            .forEachIndexed { c, k -> add(PlacedKey(k, 1.25f + c, 3 * row, 1f, row)) }
    }

    private fun pad(label: String, code: Int, hint: String? = null) = KeyDef(label, code, hint = hint)

    private val functionRight: List<PlacedKey> = buildList {
        listOf(key("Ins", UsKeyboard.INSERT), key("Home", UsKeyboard.HOME), key("PgUp", UsKeyboard.PAGE_UP))
            .forEachIndexed { c, k -> add(PlacedKey(k, c.toFloat(), 0f)) }
        listOf(key("Del", UsKeyboard.DELETE), key("End", UsKeyboard.END), key("PgDn", UsKeyboard.PAGE_DOWN))
            .forEachIndexed { c, k -> add(PlacedKey(k, c.toFloat(), 1f)) }
        add(PlacedKey(key("↑", UsKeyboard.UP), 1f, 3f))
        arrowsRow.forEachIndexed { c, k -> add(PlacedKey(k, c.toFloat(), 4f)) }

        val n = 3.5f
        val slash = UsKeyboard.KEYPAD_SLASH
        add(PlacedKey(key("Num", UsKeyboard.NUM_LOCK), n, 0f))
        listOf("/", "*", "-").forEachIndexed { i, l -> add(PlacedKey(pad(l, slash + i), n + 1 + i, 0f)) }
        add(PlacedKey(pad("+", slash + 3), n + 3, 1f, height = 2f))
        add(PlacedKey(pad("Enter", slash + 4), n + 3, 3f, height = 2f))
        // Keypad 1–9 run bottom row first; the hints are what they do with Num Lock off.
        val hints = listOf("End", "↓", "PgDn", "←", "", "→", "Home", "↑", "PgUp")
        for (d in 1..9) {
            val r = 3 - (d - 1) / 3
            add(PlacedKey(pad("$d", UsKeyboard.KEYPAD_1 + d - 1, hints[d - 1].ifEmpty { null }), n + (d - 1) % 3, r.toFloat()))
        }
        add(PlacedKey(pad("0", UsKeyboard.KEYPAD_0, "Ins"), n, 4f, width = 2f))
        add(PlacedKey(pad(".", UsKeyboard.KEYPAD_0 + 1, "Del"), n + 2, 4f))
    }

    private const val FUNCTION_GAP = 0.5f

    val FUNCTION = KeyLayout.free(
        functionLeft + functionRight.map { it.copy(x = it.x + functionLeft.maxOf { k -> k.x + k.width } + FUNCTION_GAP) },
    )

    /** [FUNCTION] cut between the F-keys and the navigation block. */
    val SPLIT_FUNCTION = KeyLayout.free(functionLeft) to KeyLayout.free(functionRight)

    // --- Portrait ---

    /** The main portrait keyboard, laid out like Gboard's 두벌식. Page 1 and 2 are symbols. 10 units wide. */
    val GBOARD_LETTERS = KeyLayout(
        listOf(
            letters("qwertyuiop"),
            listOf(spacer(0.5f)) + letters("asdfghjkl") + spacer(0.5f),
            listOf(mod("Shift", UsKeyboard.LEFT_SHIFT, 1.5f)) + letters("zxcvbnm") + key("⌫", UsKeyboard.BACKSPACE, 1.5f),
            gboardBottom(page("?123", 1, 1.5f)),
        ),
    )

    /** [GBOARD_LETTERS] with a number row on top, like Gboard's number row setting. */
    val GBOARD_LETTERS_NUMBERS = KeyLayout(listOf(digits) + GBOARD_LETTERS.rows)

    val GBOARD_SYMBOLS = KeyLayout(
        listOf(
            directs("1234567890"),
            directs("@#\$_&-+()/"),
            listOf(page("=\\<", 2, 1.5f)) + directs("*\"':;!?") + key("⌫", UsKeyboard.BACKSPACE, 1.5f),
            gboardBottom(page("ABC", 0, 1.5f)),
        ),
    )

    val GBOARD_SYMBOLS_2 = KeyLayout(
        listOf(
            directs("~`|\\{}[]<>"),
            directs("^%=_-+@#$&"),
            listOf(page("?123", 1, 1.5f)) + directs("*\"':;!?") + key("⌫", UsKeyboard.BACKSPACE, 1.5f),
            gboardBottom(page("ABC", 0, 1.5f)),
        ),
    )

    private fun gboardBottom(pageKey: KeyDef) = listOf(
        pageKey, direct(','), hanEng(), space(4f), direct('.'), key("Enter", UsKeyboard.ENTER, 1.5f),
    )

    /** Portrait, above the main keyboard. Fn sits in the same place on both pages. */
    val SPECIAL = KeyLayout(
        listOf(
            listOf(
                key("Esc", UsKeyboard.ESCAPE), key("Tab", UsKeyboard.TAB), mod("Ctrl", UsKeyboard.LEFT_CTRL),
                mod("Alt", UsKeyboard.LEFT_ALT), mod("Win", UsKeyboard.LEFT_GUI), key("Ins", UsKeyboard.INSERT),
                key("Del", UsKeyboard.DELETE), key("Home", UsKeyboard.HOME), key("End", UsKeyboard.END), fnToggle,
            ),
            listOf(
                hanEng(1.5f), mod("Shift", UsKeyboard.LEFT_SHIFT, 1.5f), key("PgUp", UsKeyboard.PAGE_UP),
                key("PgDn", UsKeyboard.PAGE_DOWN), key("←", UsKeyboard.LEFT), key("↑", UsKeyboard.UP),
                key("↓", UsKeyboard.DOWN), key("→", UsKeyboard.RIGHT), key("PrtSc", UsKeyboard.PRINT_SCREEN),
            ),
        ),
    )

    /** [SPECIAL] with Fn on. */
    val SPECIAL_FN = KeyLayout(
        listOf(
            fKeys.take(9) + fnToggle,
            fKeys.drop(9) + listOf(
                mod("Ctrl", UsKeyboard.LEFT_CTRL), mod("Alt", UsKeyboard.LEFT_ALT), mod("Shift", UsKeyboard.LEFT_SHIFT),
                key("←", UsKeyboard.LEFT), key("↑", UsKeyboard.UP), key("↓", UsKeyboard.DOWN), key("→", UsKeyboard.RIGHT),
            ),
        ),
    )
}
