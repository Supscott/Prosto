package com.jestk.browser.domain.model

/**
 * A look for the whole browser as plain data: colours, shapes, layers and drawings that the browser paints itself.
 * It comes from the theme generator, so nothing in it is trusted: numbers are already clamped by the codec, colours
 * and paths are text that the painter checks before use. Sizes are in dp.
 */
data class GenTheme(
    val name: String,
    val concept: String = "",
    val depth: GenDepth = GenDepth.FLAT,
    val radius: Float = 16f,
    /** Colour names of this theme: name to "#rrggbb" or "#rrggbbaa". */
    val palette: Map<String, String>,
    val title: GenType = GenType(weight = 700),
    val body: GenType = GenType(),
    val layout: GenLayout = GenLayout(),
    val outlines: Map<String, GenOutline> = emptyMap(),
    val iconStyle: String = "regular",
    val parts: Map<String, GenPart> = emptyMap(),
    val icons: Map<String, List<GenShape>> = emptyMap(),
    val hero: List<GenShape> = emptyList(),
    val backdrop: List<GenShape> = emptyList(),
) {
    fun part(name: String): GenPart = parts[name] ?: GenPart.EMPTY
}

enum class GenDepth { FLAT, SOFT, OUTLINE, PERIOD }

data class GenType(
    val font: String = "",
    val weight: Int = 400,
    val scale: Float = 1f,
    val spacing: Float = 0f,
    val upper: Boolean = false,
    val italic: Boolean = false,
)

data class GenLayout(
    val floatingDock: Boolean = false,
    val dockCurve: Float = 0f,
    val labelsInside: Boolean = false,
    val staggeredButtons: Boolean = false,
    val compactActiveTab: Boolean = false,
    val tiles: GenTiles = GenTiles.GRID,
    val tileSize: Float = 56f,
    val tileColors: List<String> = emptyList(),
    val homeOrder: List<GenHomeBlock> = GenHomeBlock.entries,
    val joinedSearch: Boolean = false,
    val floatingAddress: Boolean = false,
    val menu: GenMenu = GenMenu.LIST,
    val centeredTitle: Boolean = false,
    val hero: GenHero = GenHero.ABOVE,
    val heroHeight: Float = 150f,
    val titleBars: Set<String> = emptySet(),
    val scrim: String? = null,
)

enum class GenTiles { GRID, STAGGERED, WAVE, ARC, SCATTER, RING, BIG, LIST, BLOCKS }

enum class GenHomeBlock { CARD, SEARCH, TILES }

enum class GenMenu { LIST, GRID, BUBBLES }

enum class GenHero { ABOVE, MIDDLE, BOTTOM, SIDE, BEHIND, FULL, NONE }

/** One closed contour of the theme's own, drawn in a [width] x [height] box. */
data class GenOutline(val d: String, val width: Float, val height: Float, val stretch: Boolean)

/** How one part of the interface is painted; [text] is the colour of its text and icons. */
data class GenPart(
    val layers: List<GenLayer> = emptyList(),
    val text: String? = null,
    val ornaments: List<GenOrnament> = emptyList(),
) {
    companion object {
        val EMPTY = GenPart()
    }
}

data class GenLayer(
    val shape: String? = null,
    val sizes: List<Float> = listOf(8f),
    val sides: String? = null,
    /** Top, right, bottom, left. */
    val inset: List<Float> = NO_INSET,
    val strip: GenStrip? = null,
    val fill: String? = null,
    val gradient: GenGradient? = null,
    val pattern: GenPattern? = null,
    val stroke: GenStroke? = null,
    val shadows: List<GenShadow> = emptyList(),
    val bevel: GenBevel? = null,
    val opacity: Float = 1f,
    /** Points of the "edges" shape by side: share of the edge 0..1 and dp inwards. */
    val edges: Map<String, List<Pair<Float, Float>>> = emptyMap(),
    val smooth: Boolean = true,
    /** A single drawing used as a layer. */
    val drawing: GenShape? = null,
) {
    companion object {
        val NO_INSET = listOf(0f, 0f, 0f, 0f)
    }
}

data class GenStrip(val side: String, val thickness: Float, val offset: Float)

data class GenGradient(val radial: Boolean, val angle: Float, val colors: List<String>, val hard: Boolean)

data class GenPattern(val kind: String, val color: String, val scale: Float, val width: Float?)

data class GenStroke(val color: String, val width: Float, val style: String, val sides: Set<String>)

data class GenShadow(val color: String, val dx: Float, val dy: Float, val blur: Float, val inner: Boolean)

data class GenBevel(val light: String?, val dark: String?, val width: Float)

data class GenOrnament(
    val at: String,
    val width: Float,
    val height: Float,
    val dx: Float,
    val dy: Float,
    val canvasWidth: Float,
    val canvasHeight: Float,
    val shapes: List<GenShape>,
)

/** A figure of an illustration, in the units of its canvas. */
data class GenShape(
    val figure: GenFigure,
    val fill: String? = null,
    val gradient: GenGradient? = null,
    val pattern: GenPattern? = null,
    val stroke: String? = null,
    val width: Float = 2f,
    val roundCap: Boolean = true,
    val opacity: Float = 1f,
    /** Degrees and the point to turn around. */
    val rotate: Triple<Float, Float, Float>? = null,
    val repeat: GenRepeat? = null,
)

data class GenRepeat(val count: Int, val dx: Float, val dy: Float)

sealed interface GenFigure {
    data class Path(val d: String) : GenFigure
    data class Rect(val x: Float, val y: Float, val w: Float, val h: Float, val radius: Float) : GenFigure
    data class Ellipse(val cx: Float, val cy: Float, val rx: Float, val ry: Float) : GenFigure
    data class Poly(val points: List<Float>, val closed: Boolean) : GenFigure
}
