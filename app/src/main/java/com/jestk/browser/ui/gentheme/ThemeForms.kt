package com.jestk.browser.ui.gentheme

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** Room a shape needs around its content: left, top, right, bottom. */
internal data class Room(val left: Float, val top: Float, val right: Float, val bottom: Float)

/**
 * A ready shape that a theme uses by name. A figure is drawn in a 100 x 100 box and its [safe] room is in shares of
 * that box. A wide shape is computed for the size of the part, so an arrow head keeps its proportions; its room is in dp.
 */
internal sealed interface ThemeForm {
    data class Figure(val d: String, val safe: Room) : ThemeForm

    class Wide(val path: (w: Float, h: Float) -> String, val room: (w: Float, h: Float) -> Room) : ThemeForm
}

internal object ThemeForms {
    private const val FULL = 2 * PI

    private fun figure(d: String, left: Float, top: Float, right: Float, bottom: Float) = ThemeForm.Figure(d, Room(left, top, right, bottom))

    private fun wide(room: Room, path: (Float, Float) -> String) = ThemeForm.Wide(path) { _, _ -> room }

    operator fun get(name: String?): ThemeForm? = forms[name]

    private val forms: Map<String, ThemeForm> = mapOf(
        "heart" to figure(
            "M50 94C44 88 4 64 4 34C4 17 16 7 29 7C39 7 46 12 50 20C54 12 61 7 71 7C84 7 96 17 96 34C96 64 56 88 50 94Z",
            .18f, .12f, .18f, .24f,
        ),
        "star" to figure(roundPoly(polar(10) { if (it % 2 == 1) 27f else 50f }, 5f), .27f, .3f, .27f, .24f),
        "flower" to figure(petals(6, 37f, 60f), .2f, .2f, .2f, .2f),
        "clover" to figure(petals(4, 33f, 72f), .2f, .2f, .2f, .2f),
        "sun" to figure(roundPoly(polar(24) { if (it % 2 == 1) 40f else 50f }, 2f), .18f, .18f, .18f, .18f),
        "gear" to figure(gear(), .18f, .18f, .18f, .18f),
        "cloud" to figure(
            "M24 84C10 84 2 74 2 62C2 51 10 43 20 42C21 26 33 14 49 14C62 14 72 21 77 33C89 33 98 44 98 58C98 73 88 84 75 84Z",
            .2f, .28f, .2f, .2f,
        ),
        "drop" to figure("M50 3C62 20 86 42 86 63C86 83 70 97 50 97C30 97 14 83 14 63C14 42 38 20 50 3Z", .24f, .36f, .24f, .12f),
        "leaf" to figure("M6 6H54C80 6 94 22 94 46V94H46C20 94 6 78 6 54Z", .18f, .18f, .18f, .18f),
        "egg" to figure("M50 3C72 3 88 34 88 58C88 82 72 97 50 97C28 97 12 82 12 58C12 34 28 3 50 3Z", .2f, .24f, .2f, .16f),
        "hexagon" to figure(roundPoly(polar(6) { 50f }, 8f), .18f, .2f, .18f, .2f),
        "diamond" to figure(roundPoly(points(50, 2, 98, 50, 50, 98, 2, 50), 10f), .26f, .26f, .26f, .26f),
        "shield" to figure(
            "M50 3C62 11 76 14 92 14V48C92 74 74 90 50 98C26 90 8 74 8 48V14C24 14 38 11 50 3Z",
            .2f, .2f, .2f, .24f,
        ),
        "cat" to figure(
            "M12 8C13 4 17 3 20 6L36 20C45 17 55 17 64 20L80 6C83 3 87 4 88 8L93 46C95 76 76 96 50 96C24 96 5 76 7 46Z",
            .2f, .3f, .2f, .14f,
        ),
        "bear" to figure(
            "M22 6C31 6 38 11 40 18C46 16 54 16 60 18C62 11 69 6 78 6C89 6 97 14 97 25C97 32 94 38 88 41C91 46 92 52 92 58" +
                "C92 81 74 96 50 96C26 96 8 81 8 58C8 52 9 46 12 41C6 38 3 32 3 25C3 14 11 6 22 6Z",
            .2f, .3f, .2f, .14f,
        ),
        "ghost" to figure(
            "M50 4C74 4 90 21 90 46V93C90 97 86 98 83 95L73 86L61 95C58 97 55 97 52 95L50 93L48 95C45 97 42 97 39 95L27 86L17 95" +
                "C14 98 10 97 10 93V46C10 21 26 4 50 4Z",
            .2f, .2f, .2f, .26f,
        ),
        "pumpkin" to figure(
            "M44 18C44 11 47 5 54 3C57 2 60 5 58 8C56 11 56 14 56 18C62 15 69 15 75 18C90 22 98 38 98 56C98 78 86 95 70 95" +
                "C63 95 57 97 50 97C43 97 37 95 30 95C14 95 2 78 2 56C2 38 10 22 25 18C31 15 38 15 44 18Z",
            .2f, .3f, .2f, .16f,
        ),
        "tree" to figure(
            roundPoly(points(50, 2, 76, 34, 68, 34, 88, 64, 80, 64, 97, 92, 3, 92, 20, 64, 12, 64, 32, 34, 24, 34), 5f),
            .28f, .42f, .28f, .12f,
        ),
        "house" to figure(roundPoly(points(50, 4, 96, 44, 88, 44, 88, 96, 12, 96, 12, 44, 4, 44), 6f), .2f, .36f, .2f, .12f),
        "ball" to figure("M50 2A48 48 0 1 1 49.9 2Z", .18f, .18f, .18f, .18f),
        "crown" to figure(roundPoly(points(4, 22, 28, 46, 50, 10, 72, 46, 96, 22, 88, 92, 12, 92), 5f), .24f, .46f, .24f, .12f),
        "fish" to figure(
            "M4 50C14 26 34 16 52 18C66 20 75 30 81 40L95 26C98 23 100 26 99 30L94 50L99 70C100 74 98 77 95 74L81 60" +
                "C75 70 66 80 52 82C34 84 14 74 4 50Z",
            .22f, .26f, .32f, .26f,
        ),
        "bone" to figure(
            "M33 24A17.5 17.5 0 1 0 12 50A17.5 17.5 0 1 0 33 76H67A17.5 17.5 0 1 0 88 50A17.5 17.5 0 1 0 67 24Z",
            .24f, .26f, .24f, .26f,
        ),
        "bubble" to figure(
            "M22 6H78C90 6 97 14 97 25V57C97 68 90 76 78 76H52L32 95C29 98 26 96 26 92V76H22C10 76 3 68 3 57V25C3 14 10 6 22 6Z",
            .16f, .14f, .16f, .3f,
        ),
        "arrow" to ThemeForm.Wide({ w, h -> arrow(w, h, mirrored = false) }) { _, h -> Room(min(20f, h * .32f), 0f, if (h > 90) 28f else 18f, 0f) },
        "arrowLeft" to ThemeForm.Wide({ w, h -> arrow(w, h, mirrored = true) }) { _, h ->
            Room(if (h > 90) 28f else 18f, 0f, min(20f, h * .32f), 0f)
        },
        "ribbon" to ThemeForm.Wide({ w, h ->
            val n = min(16f, h * .3f)
            roundPoly(listOf(0f to 0f, w to 0f, w - n to h / 2, w to h, 0f to h, n to h / 2), 3f)
        }) { _, h -> Room(min(18f, h * .32f), 0f, min(18f, h * .32f), 0f) },
        "ticket" to wide(Room(8f, 0f, 8f, 0f)) { w, h ->
            val r = min(9f, h * .2f)
            val c = min(12f, h * .25f)
            val m = h / 2
            "M$c 0H${w - c}Q$w 0 $w ${c}V${m - r}A$r $r 0 0 0 $w ${m + r}V${h - c}Q$w $h ${w - c} ${h}H${c}Q0 $h 0 ${h - c}" +
                "V${m + r}A$r $r 0 0 0 0 ${m - r}V${c}Q0 0 $c 0Z"
        },
        "clouds" to wide(Room(4f, 2f, 4f, 0f), ::clouds),
        "hills" to wide(Room(0f, 4f, 0f, 0f)) { w, h ->
            "M0 8C${w * .12f} -16 ${w * .24f} -14 ${w * .36f} 2C${w * .46f} 12 ${w * .54f} -8 ${w * .68f} -13" +
                "C${w * .82f} -17 ${w * .92f} -4 $w 6V${h}H0Z"
        },
        "waves" to wide(Room(0f, 4f, 0f, 0f), ::waves),
        "drips" to wide(Room(2f, 0f, 2f, 4f), ::drips),
        "battlements" to wide(Room(0f, 3f, 0f, 0f)) { w, h ->
            val n = max(5, (w / 30).roundToInt()) or 1
            val s = w / n
            (0 until n).joinToString("", "M0 0", "V${h}H0Z") { "V${if (it % 2 == 1) 0 else -11}H${(it + 1) * s}" }
        },
    )

    private fun arrow(w: Float, h: Float, mirrored: Boolean): String {
        val head = min(58f, h * .8f)
        val out = min(13f, h * .22f)
        val notch = min(16f, h * .28f)
        val points = listOf(
            0f to 0f, w - head to 0f, w - head to -out, w to h / 2, w - head to h + out, w - head to h, 0f to h, notch to h / 2,
        ).map { (x, y) -> (if (mirrored) w - x else x) to y }
        return roundPoly(points, 5f, 2f, 5f, 7f, 5f, 2f, 5f, 3f)
    }

    private fun clouds(w: Float, h: Float): String {
        val n = max(3, (w / 62).roundToInt())
        val s = w / n
        val tall = floatArrayOf(.9f, 1.25f, .75f, 1.1f, .85f, 1.2f)
        val puffs = (0 until n).joinToString("") { i ->
            val top = -15 * tall[i % 6]
            "C${i * s + s * .02f} $top ${i * s + s * .98f} $top ${(i + 1) * s} ${if (i == n - 1) 10 else 6}"
        }
        return "M0 ${h - 14}V10${puffs}V${h - 14}Q$w $h ${w - 14} ${h}H14Q0 $h 0 ${h - 14}Z"
    }

    private fun waves(w: Float, h: Float): String {
        val n = max(2, (w / 64).roundToInt())
        val s = w / n
        return (0 until n).joinToString("", "M0 2", "V${h}H0Z") { i ->
            val x = i * s
            "C${x + s * .3f} 4 ${x + s * .42f} -13 ${x + s * .72f} -12C${x + s * .6f} -6 ${x + s * .72f} 3 ${x + s} 2"
        }
    }

    private fun drips(w: Float, h: Float): String {
        val n = max(4, (w / 40).roundToInt())
        val s = w / n
        val long = floatArrayOf(.4f, 1f, .55f, .8f, .3f, .95f, .6f)
        val base = h - 4
        val drops = (n - 1 downTo 0).joinToString("") { i ->
            val x = i * s
            val low = base + 13 * long[i % 7] + 3
            "C${x + s} $low ${x + s * .35f} $low ${x + s * .3f} ${base}Q${x + s * .15f} ${h - 9} $x $base"
        }
        return "M12 0H${w - 12}Q$w 0 $w 12V$base${drops}V12Q0 0 12 0Z"
    }

    private fun points(vararg xy: Int) = xy.toList().chunked(2) { (x, y) -> x.toFloat() to y.toFloat() }

    private fun polar(n: Int, radius: (Int) -> Float) = List(n) { i ->
        val a = -PI / 2 + i * FULL / n
        (50 + radius(i) * cos(a)).toFloat() to (50 + radius(i) * sin(a)).toFloat()
    }

    private fun gear(): String {
        val tooth = listOf(-.25 to 37, -.17 to 49, .17 to 49, .25 to 37)
        val points = (0 until 8).flatMap { i ->
            val a = -PI / 2 + i * PI / 4
            tooth.map { (t, r) -> (50 + r * cos(a + t)).toFloat() to (50 + r * sin(a + t)).toFloat() }
        }
        return roundPoly(points, 2.5f)
    }

    /** A polygon with rounded corners; one radius for all corners or one for each. */
    private fun roundPoly(points: List<Pair<Float, Float>>, vararg radii: Float): String {
        val n = points.size
        return points.indices.joinToString("", postfix = "Z") { i ->
            val (cx, cy) = points[i]
            fun towards(p: Pair<Float, Float>): String {
                val dx = p.first - cx
                val dy = p.second - cy
                val length = hypot(dx, dy).takeIf { it > 0f } ?: 1f
                val k = min(radii[i % radii.size], length * .45f)
                return "${cx + dx / length * k} ${cy + dy / length * k}"
            }
            "${if (i == 0) "M" else "L"}${towards(points[(i + n - 1) % n])}Q$cx $cy ${towards(points[(i + 1) % n])}"
        }
    }

    private fun petals(n: Int, inner: Float, outer: Float): String {
        fun point(angle: Double, r: Float) = "${(50 + r * cos(angle)).toFloat()} ${(50 + r * sin(angle)).toFloat()}"
        return (0 until n).joinToString("", postfix = "Z") { i ->
            val a = -PI / 2 + (i - .5) * FULL / n
            val b = a + FULL / n
            val tenth = (b - a) / 2 * .1
            (if (i == 0) "M${point(a, inner)}" else "") + "C${point(a + tenth, outer)} ${point(b - tenth, outer)} ${point(b, inner)}"
        }
    }
}
