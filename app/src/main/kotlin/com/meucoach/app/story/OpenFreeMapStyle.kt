package com.meucoach.app.story

import com.meucoach.core.domain.story.StoryMapStyle
import org.json.JSONArray
import org.json.JSONObject

/**
 * OpenFreeMap vector basemap (OSM data) trimmed for a 9:16 story.
 *
 * The stock MapLibre styles render place/street labels at 10–14 px, which is
 * unreadable in a 1080×1920 video, and sprinkle POI/transit icons that fight
 * with the route. We keep the geometry/colors of the "liberty" style, hide the
 * clutter and bump the text sizes/contrast so the region is recognizable at
 * 1080×1920. No API key and no per-view limits (openfreemap.org).
 */
internal object OpenFreeMapStyle {
    const val STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"

    /** Autoral dark: grafite de fundo e água azul-petróleo (MAP-04). */
    const val DARK_BACKGROUND = "#101418"
    const val DARK_WATER = "#184A5E"
    const val DARK_WATER_LINE = "#1E5A74"
    const val DARK_PARK = "#1E3329"
    const val DARK_PARK_OUTLINE = "#2A4A3A"
    const val DARK_LABEL = "#F4F6F7"
    const val DARK_HALO = "#0B0D10"

    /** Autoral light: fundo quente claro, mesma hierarquia do dark (MAP-04). */
    const val LIGHT_BACKGROUND = "#F2EFE8"

    private const val ELEVATION_TILES =
        "https://s3.amazonaws.com/elevation-tiles-prod/terrarium/{z}/{x}/{y}.png"

    @Suppress("DEPRECATION")
    fun customize(json: String, style: StoryMapStyle = StoryMapStyle.MEUCOACH_DARK): String {
        // Satellite is out of the MVP by license (ADR 0040 §2.4): old jobs
        // still decode the enum value, but the flow renders the dark style
        // instead of Esri imagery.
        val effective = if (style == StoryMapStyle.SATELLITE) StoryMapStyle.MEUCOACH_DARK else style
        val root = JSONObject(json)
        val source = root.optJSONArray("layers") ?: return json
        val layers = JSONArray()
        for (index in 0 until source.length()) {
            val layer = source.optJSONObject(index) ?: continue
            if (isClutter(layer.optString("id"), effective)) continue
            val type = layer.optString("type")
            if (type == "symbol") customizeLabel(layer, effective)
            // Sprite-dependent patterns become the MapLibre magenta/green
            // "missing image" placeholder when the sprite is slow or absent,
            // which is very visible at replay zoom. The story never needs them.
            layer.optJSONObject("paint")?.remove("fill-pattern")
            if (effective == StoryMapStyle.MEUCOACH_DARK) applyDarkPaint(layer)
            if (effective == StoryMapStyle.MEUCOACH_LIGHT) applyLightPaint(layer)
            layers.put(layer)
        }
        val result = styledLayers(effective, root, layers)
        root.put("layers", result)
        return root.toString()
    }

    private fun customizeLabel(layer: JSONObject, style: StoryMapStyle) {
        val layout = layer.optJSONObject("layout") ?: return
        // Icons need the sprite sheet; text does not. Dropping the icons keeps
        // place/city/street labels and removes the missing-sprite placeholder.
        layout.remove("icon-image")
        layout.remove("icon-size")
        layout.remove("icon-allow-overlap")
        layout.remove("icon-ignore-placement")
        layout.remove("icon-padding")
        layout.remove("icon-rotation-alignment")
        layout.remove("icon-text-fit")
        if (!layout.has("text-field")) return
        val label = labelFor(layer.optString("id")) ?: return
        layout.put("text-size", label.size)
        val paint = layer.optJSONObject("paint") ?: JSONObject().also { layer.put("paint", it) }
        if (style == StoryMapStyle.MEUCOACH_DARK) {
            paint.put("text-color", DARK_LABEL)
            paint.put("text-halo-color", DARK_HALO)
        } else {
            label.color?.let { paint.put("text-color", it) }
            paint.put("text-halo-color", "#FFFFFF")
        }
        paint.put("text-halo-width", 1.8)
    }

    @Suppress("DEPRECATION")
    private fun styledLayers(style: StoryMapStyle, root: JSONObject, layers: JSONArray): JSONArray = when (style) {
        StoryMapStyle.TERRAIN -> withTerrain(root, layers)

        StoryMapStyle.MEUCOACH_DARK -> withMeuCoachDark(layers)

        StoryMapStyle.MEUCOACH_LIGHT -> withMeuCoachLight(layers)

        // Legacy jobs still decode SATELLITE; customize() normalizes it to
        // dark before reaching here, so this branch is a fallback only.
        StoryMapStyle.SATELLITE -> withMeuCoachDark(layers)

        // Legacy liberty: trimmed geometry only.
        StoryMapStyle.CLASSIC,
        -> layers
    }

    /**
     * MeuCoach Dark: grafite ao fundo, água azul-petróleo, parques verde
     * dessaturado e vias principais finas e claras. Os layers já chegam sem
     * POI/transporte/aeroway/vias menores ([isClutter]); aqui só remapeamos
     * as cores que o liberty desenha claras.
     */
    private fun withMeuCoachDark(layers: JSONArray): JSONArray = layers

    /**
     * MeuCoach Light: mesma hierarquia do dark sobre base clara, com o
     * contraste AA do liberty (texto escuro sobre fundo claro). O fundo ganha
     * um tom quente autoral; o restante mantém as cores do liberty.
     */
    private fun withMeuCoachLight(layers: JSONArray): JSONArray = layers

    /**
     * Hillshade over the vector basemap: cheap relief that reads as "terrain"
     * even on the top-down snapshot. Tiles come from the public Mapzen terrain
     * set hosted on AWS; attribution is required and rendered on the frame.
     */
    private fun withTerrain(root: JSONObject, layers: JSONArray): JSONArray {
        val sources = root.optJSONObject("sources") ?: JSONObject().also { root.put("sources", it) }
        sources.put(
            TERRAIN_SOURCE,
            JSONObject(
                """
                {
                  "type": "raster-dem",
                  "tiles": ["$ELEVATION_TILES"],
                  "encoding": "terrarium",
                  "tileSize": 256,
                  "attribution": "Elevation: Mapzen"
                }
                """.trimIndent(),
            ),
        )
        val hillshade = JSONObject(
            """
            {
              "id": "terrain-hillshade",
              "type": "hillshade",
              "source": "$TERRAIN_SOURCE",
              "paint": {
                "hillshade-exaggeration": 0.35,
                "hillshade-shadow-color": "#3A3226",
                "hillshade-highlight-color": "#FFF6E5",
                "hillshade-accent-color": "#6B5A45"
              }
            }
            """.trimIndent(),
        )
        // Drawn under every label so street names stay readable.
        val result = JSONArray()
        var inserted = false
        for (index in 0 until layers.length()) {
            val layer = layers.getJSONObject(index)
            if (!inserted && layer.optString("type") == "symbol") {
                result.put(hillshade)
                inserted = true
            }
            result.put(layer)
        }
        if (!inserted) result.put(hillshade)
        return result
    }

    private const val TERRAIN_SOURCE = "terrain-dem"

    /**
     * Grafite, água azul-petróleo e parques dessaturados. As cores do liberty
     * são claras por padrão; cada fill/line conhecido é remapeado para a
     * paleta autoral sem tocar em expressões de zoom (só cor/opacidade).
     */
    private fun applyDarkPaint(layer: JSONObject) {
        val id = layer.optString("id")
        if (id == "background") {
            layer.optJSONObject("paint")?.put("background-color", DARK_BACKGROUND)
            return
        }
        if (id == "natural_earth") {
            layer.optJSONObject("paint")?.put("raster-opacity", 0.12)
            return
        }
        val paint = layer.optJSONObject("paint") ?: return
        if (paintDarkFill(id, paint)) return
        paintDarkLine(layer, paint)
    }

    /** Fill layers; true when [id] was handled. */
    private fun paintDarkFill(id: String, paint: JSONObject): Boolean {
        when (id) {
            "park" -> {
                paint.put("fill-color", DARK_PARK)
                paint.put("fill-outline-color", DARK_PARK_OUTLINE)
            }

            "park_outline" -> paint.put("line-color", DARK_PARK_OUTLINE)

            "landuse_residential" -> paint.put("fill-color", "#161A1F")

            "landcover_wood", "landcover_grass" -> {
                paint.put("fill-color", "#1C2F26")
                paint.put("fill-opacity", 0.85)
            }

            "landcover_ice" -> paint.put("fill-color", "#1B242E")

            "landcover_sand" -> paint.put("fill-color", "#232830")

            "landuse_pitch", "landuse_track" -> paint.put("fill-color", "#1D2A24")

            "landuse_cemetery" -> paint.put("fill-color", "#1A2620")

            "landuse_hospital" -> paint.put("fill-color", "#251E22")

            "landuse_school" -> paint.put("fill-color", "#1F251B")

            "landcover_wetland" -> paint.put("fill-opacity", 0.3)

            "water" -> paint.put("fill-color", DARK_WATER)

            "building" -> {
                paint.put("fill-color", "#1E242B")
                paint.put("fill-outline-color", "#2A323B")
            }

            // 3D replay: the extrusion layer is kept for the live chase camera.
            // Heights come from `render_height` in OpenMapTiles; a solid
            // graphite facade reads as volume over the dark basemap.
            "building-3d" -> {
                paint.put("fill-extrusion-color", "#20262E")
                paint.put("fill-extrusion-opacity", 0.92)
                // Flat extrusion: the vertical gradient is broken on some
                // GLES drivers (SwiftShader renders uninitialized colors).
            }

            else -> return false
        }
        return true
    }

    /** Line layers: waterways, boundaries and the arterial road network. */
    private fun paintDarkLine(layer: JSONObject, paint: JSONObject) {
        val id = layer.optString("id")
        val type = layer.optString("type")
        val sourceLayer = layer.optString("source-layer")
        if (sourceLayer == "waterway" && type == "line") {
            paint.put("line-color", DARK_WATER_LINE)
            return
        }
        if (id.startsWith("boundary")) {
            paint.put("line-color", "#5A6169")
            return
        }
        if (sourceLayer != "transportation" || type != "line") return
        if (id.contains("casing")) {
            paint.put("line-color", DARK_HALO)
            return
        }
        paint.put("line-color", roadColor(id))
    }

    private fun roadColor(id: String): String = when {
        id.contains("motorway") || id.contains("trunk") || id.contains("primary") -> "#CBD2D9"
        id.contains("secondary") || id.contains("tertiary") -> "#9AA3AD"
        else -> "#7D868F"
    }

    private fun applyLightPaint(layer: JSONObject) {
        val id = layer.optString("id")
        val paint = layer.optJSONObject("paint") ?: return
        when (id) {
            "background" -> paint.put("background-color", LIGHT_BACKGROUND)

            "building-3d" -> {
                paint.put("fill-extrusion-color", "#E7E1D6")
                paint.put("fill-extrusion-opacity", 0.9)
                // Flat extrusion: the vertical gradient is broken on some
                // GLES drivers (SwiftShader renders uninitialized colors).
            }
        }
    }

    /**
     * POI, transit and airport icons add noise over a 1080 px-wide route, and
     * their labels are too small to read after the Instagram re-encode. The
     * autoral styles also hide rail/transit geometry, aerodromes and minor
     * streets/links: o mapa mantém cidade, bairro, parques, água, avenidas e
     * trilhas (path), sem a malha fina que compete com a rota lima.
     */
    private fun isClutter(id: String, style: StoryMapStyle = StoryMapStyle.MEUCOACH_DARK): Boolean {
        if (id.startsWith("poi_") || id.startsWith("transit_") || id.startsWith("airport_")) return true
        if (id in BASE_CLUTTER) return true
        if (style != StoryMapStyle.MEUCOACH_DARK && style != StoryMapStyle.MEUCOACH_LIGHT) return false
        if (id in MINOR_EXACT_CLUTTER) return true
        return MINOR_PART_CLUTTER.any { part -> id.contains(part) }
    }

    private val BASE_CLUTTER = setOf("poi_transit", "airport")
    private val MINOR_EXACT_CLUTTER = setOf(
        "road_area_pattern",
        "highway-name-minor",
    )
    private val MINOR_PART_CLUTTER = listOf(
        "aeroway_",
        "rail",
        "service_track",
        "_minor",
        "_street",
        "_link",
    )

    private data class Label(val size: Int, val color: String?)

    private fun labelFor(id: String): Label? = when {
        id == "label_city_capital" -> Label(28, "#0B0D10")
        id == "label_city" -> Label(26, "#0B0D10")
        id.startsWith("label_country") -> Label(22, "#0B0D10")
        id.startsWith("label_town") -> Label(22, "#111418")
        id.startsWith("label_village") -> Label(20, "#111418")
        id.startsWith("label_other") -> Label(19, "#1B1F24")
        id.startsWith("label_state") -> Label(20, "#111418")
        id.startsWith("highway-name") -> Label(18, "#2B3036")
        id == "waterway_line_label" || id.startsWith("water_name") -> Label(20, "#2E5A80")
        id.startsWith("highway-shield") || id.startsWith("road_shield") -> Label(14, null)
        else -> null
    }
}
