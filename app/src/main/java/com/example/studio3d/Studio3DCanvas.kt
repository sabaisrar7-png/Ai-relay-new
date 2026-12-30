package com.example.studio3d

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import com.example.data.LightingPreset
import com.example.data.PrimitiveType
import com.example.data.SceneObject
import com.example.ui.theme.CobaltBright
import com.example.ui.theme.ObsidianBg
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private data class Vec3(val x: Float, val y: Float, val z: Float) {
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    fun cross(o: Vec3) = Vec3(
        y * o.z - z * o.y,
        z * o.x - x * o.z,
        x * o.y - y * o.x
    )
    fun dot(o: Vec3) = x * o.x + y * o.y + z * o.z
    fun normalized(): Vec3 {
        val len = sqrt(x * x + y * y + z * z)
        return if (len > 1e-5f) Vec3(x / len, y / len, z / len) else Vec3(0f, 1f, 0f)
    }
}

private data class ProjectedFace(
    val points: List<Offset>,
    val depth: Float,
    val fillColor: Color,
    val strokeColor: Color
)

@Composable
fun Studio3DCanvas(
    objects: List<SceneObject>,
    selectedId: String?,
    lightingPreset: LightingPreset,
    yawDeg: Float,
    pitchDeg: Float,
    distance: Float,
    onOrbit: (deltaYaw: Float, deltaPitch: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onOrbit(dragAmount.x * 0.45f, -dragAmount.y * 0.35f)
                }
            }
    ) {
        val yaw = yawDeg * PI.toFloat() / 180f
        val pitch = pitchDeg.coerceIn(-75f, 75f) * PI.toFloat() / 180f
        val dist = distance.coerceIn(4f, 16f)

        val camPos = Vec3(
            x = dist * cos(pitch) * sin(yaw),
            y = dist * sin(pitch) + 1.2f,
            z = dist * cos(pitch) * cos(yaw)
        )
        val target = Vec3(0f, 0.7f, 0f)
        val forward = (target - camPos).normalized()
        val right = forward.cross(Vec3(0f, 1f, 0f)).normalized()
        val up = right.cross(forward).normalized()
        val focal = minOf(size.width, size.height) * 0.92f
        val cx = size.width / 2f
        val cy = size.height / 2f

        fun project(v: Vec3): Pair<Offset, Float>? {
            val rel = v - camPos
            val zCam = rel.dot(forward)
            if (zCam <= 0.15f) return null
            val xCam = rel.dot(right)
            val yCam = rel.dot(up)
            return Offset(
                x = cx + (xCam / zCam) * focal,
                y = cy - (yCam / zCam) * focal
            ) to zCam
        }

        // Studio grid
        drawStudioGrid(::project)

        val lightDir = Vec3(lightingPreset.lightDirX, lightingPreset.lightDirY, lightingPreset.lightDirZ).normalized()
        val facesToDraw = mutableListOf<ProjectedFace>()

        objects.forEach { obj ->
            val baseColor = Color(obj.colorHex)
            val isSelected = obj.id == selectedId
            val meshFaces = buildMeshFaces(obj)

            meshFaces.forEach { quad ->
                val transformed = quad.map { transformPoint(it, obj) }
                val projected = transformed.map { project(it) }
                if (projected.any { it == null }) return@forEach

                val p0 = transformed[0]
                val p1 = transformed[1]
                val p2 = transformed[2]
                val normal = (p1 - p0).cross(p2 - p0).normalized()
                val diff = normal.dot(lightDir).coerceAtLeast(0f)
                val shade = (0.28f + diff * 0.72f).coerceIn(0.22f, 1.0f)

                val shadedColor = Color(
                    red = (baseColor.red * shade).coerceIn(0f, 1f),
                    green = (baseColor.green * shade).coerceIn(0f, 1f),
                    blue = (baseColor.blue * shade).coerceIn(0f, 1f),
                    alpha = 0.95f
                )
                val avgDepth = projected.filterNotNull().map { it.second }.average().toFloat()
                facesToDraw.add(
                    ProjectedFace(
                        points = projected.filterNotNull().map { it.first },
                        depth = avgDepth,
                        fillColor = shadedColor,
                        strokeColor = if (isSelected) CobaltBright else Color.Black.copy(alpha = 0.25f)
                    )
                )
            }
        }

        facesToDraw.sortedByDescending { it.depth }.forEach { face ->
            if (face.points.size < 3) return@forEach
            val path = Path().apply {
                moveTo(face.points[0].x, face.points[0].y)
                for (i in 1 until face.points.size) {
                    lineTo(face.points[i].x, face.points[i].y)
                }
                close()
            }
            drawPath(path = path, color = face.fillColor)
            drawPath(
                path = path,
                color = face.strokeColor,
                style = Stroke(width = if (face.strokeColor == CobaltBright) 2f else 0.8f)
            )
        }
    }
}

private fun DrawScope.drawStudioGrid(project: (Vec3) -> Pair<Offset, Float>?) {
    val gridColor = Color(0xFF23232D)
    for (i in -5..5) {
        val f = i.toFloat()
        val xColor = if (i == 0) Color(0xFFEF4444).copy(alpha = 0.5f) else gridColor
        val zColor = if (i == 0) CobaltBright.copy(alpha = 0.5f) else gridColor

        val a1 = project(Vec3(f, 0f, -5f))
        val b1 = project(Vec3(f, 0f, 5f))
        if (a1 != null && b1 != null) {
            drawLine(zColor, a1.first, b1.first, strokeWidth = if (i == 0) 2.2f else 1f)
        }

        val a2 = project(Vec3(-5f, 0f, f))
        val b2 = project(Vec3(5f, 0f, f))
        if (a2 != null && b2 != null) {
            drawLine(xColor, a2.first, b2.first, strokeWidth = if (i == 0) 2.2f else 1f)
        }
    }
}

private fun transformPoint(local: Vec3, obj: SceneObject): Vec3 {
    var x = local.x * obj.scale
    var y = local.y * obj.scale
    var z = local.z * obj.scale

    val ry = obj.rotY * PI.toFloat() / 180f
    val rx = obj.rotX * PI.toFloat() / 180f

    val tx = x * cos(ry) + z * sin(ry)
    val tz = -x * sin(ry) + z * cos(ry)
    x = tx; z = tz

    val ty = y * cos(rx) - z * sin(rx)
    val tz2 = y * sin(rx) + z * cos(rx)
    y = ty; z = tz2

    return Vec3(x + obj.posX, y + obj.posY, z + obj.posZ)
}

private fun buildMeshFaces(obj: SceneObject): List<List<Vec3>> {
    return when (obj.type) {
        PrimitiveType.CUBE -> buildCubeFaces(0.6f)
        PrimitiveType.PLANE -> listOf(
            listOf(Vec3(-1.2f, 0f, -1.2f), Vec3(1.2f, 0f, -1.2f), Vec3(1.2f, 0f, 1.2f), Vec3(-1.2f, 0f, 1.2f))
        )
        PrimitiveType.CYLINDER -> buildCylinderFaces(0.55f, 1.2f, 12)
        PrimitiveType.CONE -> buildConeFaces(0.65f, 1.4f, 12)
        PrimitiveType.SPHERE -> buildSphereFaces(0.62f, 8, 12)
        PrimitiveType.TORUS -> buildTorusFaces(0.62f, 0.22f, 12, 8)
    }
}

private fun buildCubeFaces(h: Float): List<List<Vec3>> {
    val v = arrayOf(
        Vec3(-h, -h, -h), Vec3(h, -h, -h), Vec3(h, h, -h), Vec3(-h, h, -h),
        Vec3(-h, -h, h), Vec3(h, -h, h), Vec3(h, h, h), Vec3(-h, h, h)
    )
    return listOf(
        listOf(v[0], v[3], v[2], v[1]),
        listOf(v[4], v[5], v[6], v[7]),
        listOf(v[0], v[1], v[5], v[4]),
        listOf(v[2], v[3], v[7], v[6]),
        listOf(v[1], v[2], v[6], v[5]),
        listOf(v[3], v[0], v[4], v[7])
    )
}

private fun buildCylinderFaces(r: Float, h: Float, segs: Int): List<List<Vec3>> {
    val faces = mutableListOf<List<Vec3>>()
    val hh = h / 2f
    val top = (0 until segs).map { i ->
        val a = (2.0 * PI * i / segs).toFloat()
        Vec3(r * cos(a), hh, r * sin(a))
    }
    val bot = (0 until segs).map { i ->
        val a = (2.0 * PI * i / segs).toFloat()
        Vec3(r * cos(a), -hh, r * sin(a))
    }
    for (i in 0 until segs) {
        val next = (i + 1) % segs
        faces.add(listOf(bot[i], top[i], top[next], bot[next]))
    }
    faces.add(top)
    faces.add(bot.reversed())
    return faces
}

private fun buildConeFaces(r: Float, h: Float, segs: Int): List<List<Vec3>> {
    val faces = mutableListOf<List<Vec3>>()
    val apex = Vec3(0f, h / 2f, 0f)
    val base = (0 until segs).map { i ->
        val a = (2.0 * PI * i / segs).toFloat()
        Vec3(r * cos(a), -h / 2f, r * sin(a))
    }
    for (i in 0 until segs) {
        val next = (i + 1) % segs
        faces.add(listOf(base[i], apex, base[next]))
    }
    faces.add(base.reversed())
    return faces
}

private fun buildSphereFaces(r: Float, stacks: Int, slices: Int): List<List<Vec3>> {
    val faces = mutableListOf<List<Vec3>>()
    for (st in 0 until stacks) {
        val p1 = (-PI / 2.0 + PI * st / stacks).toFloat()
        val p2 = (-PI / 2.0 + PI * (st + 1) / stacks).toFloat()
        for (sl in 0 until slices) {
            val t1 = (2.0 * PI * sl / slices).toFloat()
            val t2 = (2.0 * PI * (sl + 1) / slices).toFloat()
            val v0 = Vec3(r * cos(p1) * cos(t1), r * sin(p1), r * cos(p1) * sin(t1))
            val v1 = Vec3(r * cos(p2) * cos(t1), r * sin(p2), r * cos(p2) * sin(t1))
            val v2 = Vec3(r * cos(p2) * cos(t2), r * sin(p2), r * cos(p2) * sin(t2))
            val v3 = Vec3(r * cos(p1) * cos(t2), r * sin(p1), r * cos(p1) * sin(t2))
            faces.add(listOf(v0, v1, v2, v3))
        }
    }
    return faces
}

private fun buildTorusFaces(majorR: Float, minorR: Float, majorSegs: Int, minorSegs: Int): List<List<Vec3>> {
    val faces = mutableListOf<List<Vec3>>()
    fun pt(u: Float, v: Float): Vec3 = Vec3(
        (majorR + minorR * cos(v)) * cos(u),
        minorR * sin(v),
        (majorR + minorR * cos(v)) * sin(u)
    )
    for (i in 0 until majorSegs) {
        val u1 = (2.0 * PI * i / majorSegs).toFloat()
        val u2 = (2.0 * PI * (i + 1) / majorSegs).toFloat()
        for (j in 0 until minorSegs) {
            val v1 = (2.0 * PI * j / minorSegs).toFloat()
            val v2 = (2.0 * PI * (j + 1) / minorSegs).toFloat()
            faces.add(listOf(pt(u1, v1), pt(u2, v1), pt(u2, v2), pt(u1, v2)))
        }
    }
    return faces
}
