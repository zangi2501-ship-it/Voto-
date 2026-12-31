package com.example.data

import android.content.Context
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min

data class GeoBox(val x0: Float, val y0: Float, val x1: Float, val y1: Float) {
    val width: Float get() = max(1f, x1 - x0)
    val height: Float get() = max(1f, y1 - y0)
    val centerX: Float get() = (x0 + x1) * 0.5f
    val centerY: Float get() = (y0 + y1) * 0.5f
}

data class GeoRing(val xs: FloatArray, val ys: FloatArray)

class GeoSection(
    val sec: Int,
    val mun: Int,
    val df: Int,
    val dl: Int,
    val tipo: Int,
    val path: Path,
    val rings: List<GeoRing>,
    val box: GeoBox
) {
    fun contains(px: Float, py: Float): Boolean {
        if (px < box.x0 || px > box.x1 || py < box.y0 || py > box.y1) return false
        var inside = false
        for (ring in rings) {
            val n = ring.xs.size
            if (n < 3) continue
            var j = n - 1
            for (i in 0 until n) {
                val xi = ring.xs[i]; val yi = ring.ys[i]
                val xj = ring.xs[j]; val yj = ring.ys[j]
                val intersect = ((yi > py) != (yj > py)) &&
                    (px < (xj - xi) * (py - yi) / ((yj - yi).let { if (it == 0f) 1e-6f else it }) + xi)
                if (intersect) inside = !inside
                j = i
            }
        }
        return inside
    }
}

class GeoDataset(
    val items: List<GeoSection>,
    val porSec: Map<Int, GeoSection>,
    val box: GeoBox
)

object GeoRepository {
    @Volatile
    private var cachedGeo: GeoDataset? = null

    @Volatile
    private var cachedHist: Map<String, Map<String, HistoricoSeccion>>? = null

    private val numRegex = Regex("-?\\d+")

    suspend fun loadRosalesHist(context: Context): Map<String, Map<String, HistoricoSeccion>> {
        cachedHist?.let { return it }
        return withContext(Dispatchers.IO) {
            cachedHist?.let { return@withContext it }
            val json = context.assets.open("rosales_hist.json").bufferedReader().use { it.readText() }
            StateJsonCodec.decodeHistoricoJson(json).also { cachedHist = it }
        }
    }

    suspend fun loadChihuahuaGeo(context: Context): GeoDataset {
        cachedGeo?.let { return it }
        return withContext(Dispatchers.Default) {
            cachedGeo?.let { return@withContext it }
            val raw = context.assets.open("chihuahua_geo.json").bufferedReader().use { it.readText() }
            val root = JSONObject(raw)
            val arr = root.getJSONArray("s")
            var gx0 = Float.MAX_VALUE
            var gy0 = Float.MAX_VALUE
            var gx1 = -Float.MAX_VALUE
            var gy1 = -Float.MAX_VALUE

            val items = ArrayList<GeoSection>(arr.length())
            val porSec = HashMap<Int, GeoSection>(arr.length())

            for (idx in 0 until arr.length()) {
                val row = arr.getJSONArray(idx)
                val sec = row.getInt(0)
                val mun = row.getInt(1)
                val df = row.getInt(2)
                val dl = row.getInt(3)
                val tipo = row.getInt(4)
                val d = row.getString(5)

                var x0 = Float.MAX_VALUE
                var y0 = Float.MAX_VALUE
                var x1 = -Float.MAX_VALUE
                var y1 = -Float.MAX_VALUE
                val path = Path().apply { fillType = PathFillType.EvenOdd }
                val rings = ArrayList<GeoRing>(2)

                val subs = d.split('M')
                for (sub in subs) {
                    if (sub.isEmpty()) continue
                    val matches = numRegex.findAll(sub)
                    val nums = ArrayList<Int>(32)
                    for (m in matches) nums.add(m.value.toInt())
                    if (nums.size < 4) continue

                    val count = nums.size / 2
                    val xs = FloatArray(count)
                    val ys = FloatArray(count)
                    var cx = nums[0]
                    var cy = nums[1]
                    xs[0] = cx.toFloat()
                    ys[0] = cy.toFloat()
                    path.moveTo(xs[0], ys[0])
                    if (xs[0] < x0) x0 = xs[0]
                    if (xs[0] > x1) x1 = xs[0]
                    if (ys[0] < y0) y0 = ys[0]
                    if (ys[0] > y1) y1 = ys[0]

                    var pIdx = 1
                    var k = 2
                    while (k + 1 < nums.size) {
                        cx += nums[k]
                        cy += nums[k + 1]
                        val fx = cx.toFloat()
                        val fy = cy.toFloat()
                        xs[pIdx] = fx
                        ys[pIdx] = fy
                        path.lineTo(fx, fy)
                        if (fx < x0) x0 = fx
                        if (fx > x1) x1 = fx
                        if (fy < y0) y0 = fy
                        if (fy > y1) y1 = fy
                        pIdx++
                        k += 2
                    }
                    path.close()
                    rings.add(GeoRing(xs, ys))
                }

                if (x0 < gx0) gx0 = x0
                if (y0 < gy0) gy0 = y0
                if (x1 > gx1) gx1 = x1
                if (y1 > gy1) gy1 = y1

                val gs = GeoSection(sec, mun, df, dl, tipo, path, rings, GeoBox(x0, y0, x1, y1))
                items.add(gs)
                porSec[sec] = gs
            }

            GeoDataset(items, porSec, GeoBox(gx0, gy0, gx1, gy1)).also { cachedGeo = it }
        }
    }

    fun cajaDe(its: List<GeoSection>, fallback: GeoBox): GeoBox {
        if (its.isEmpty()) return fallback
        var x0 = Float.MAX_VALUE
        var y0 = Float.MAX_VALUE
        var x1 = -Float.MAX_VALUE
        var y1 = -Float.MAX_VALUE
        for (i in its) {
            x0 = min(x0, i.box.x0)
            y0 = min(y0, i.box.y0)
            x1 = max(x1, i.box.x1)
            y1 = max(y1, i.box.y1)
        }
        return GeoBox(x0, y0, x1, y1)
    }
}
