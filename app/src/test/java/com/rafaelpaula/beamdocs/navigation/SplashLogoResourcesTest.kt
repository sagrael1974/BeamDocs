package com.rafaelpaula.beamdocs.navigation

import com.rafaelpaula.beamdocs.architecture.ProductionSourceCorpus
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/**
 * The splash icon is the launcher icon's logo with one sweep of light over it. The splash lifts at
 * the first screen's readiness, at any frame of the sweep, and with animations off the system shows
 * only the last frame - so both ends of the animation have to be the plain logo the launcher just
 * zoomed from.
 */
class SplashLogoResourcesTest {

    @Test
    fun theFirstFrameIsTheStaticLogo() {
        animatedProperties().forEach { property ->
            assertEquals(
                "${property.target}.${property.name} starts away from the static logo",
                staticValue(property.target, property.name),
                property.first,
                0f,
            )
        }
    }

    @Test
    fun theSweepBandIsInvisibleAtRestAndOnTheLastFrame() {
        assertEquals(0f, staticValue("sweep_band", "fillAlpha"), 0f)
        val alpha = animatedProperties().single { it.target == "sweep_band" && it.name == "fillAlpha" }
        assertEquals(0f, alpha.first, 0f)
        assertEquals(0f, alpha.last, 0f)
    }

    @Test
    fun theSweepStaysWithinTheSplashLimits() {
        val properties = animatedProperties()
        val end = properties.maxOf { it.startOffset + it.duration }
        // Android's splash guidance: at most 1000 ms, and a delayed start of at most 166 ms.
        assertTrue("sweep runs $end ms", end <= 1000)
        assertTrue("sweep waits too long to start", properties.minOf { it.startOffset } <= 166)
        assertEquals(end, themeItem("windowSplashScreenAnimationDuration").toLong())
    }

    @Test
    fun onlyAndroid12AndLaterGetTheAnimatedIcon() {
        assertEquals("@drawable/splash_icon", themeItem("windowSplashScreenAnimatedIcon"))
        assertEquals("@drawable/splash_logo", splashIconAlias("values"))
        assertEquals("@drawable/splash_logo_animated", splashIconAlias("values-v31"))
        assertEquals(
            "@drawable/splash_logo",
            xml("drawable/splash_logo_animated.xml").documentElement.getAttributeNS(ANDROID, "drawable"),
        )
    }

    private data class AnimatedProperty(
        val target: String,
        val name: String,
        val first: Float,
        val last: Float,
        val startOffset: Long,
        val duration: Long,
    )

    private fun animatedProperties(): List<AnimatedProperty> {
        val targets = xml("drawable/splash_logo_animated.xml").getElementsByTagName("target").elements()
        return targets.flatMap { target ->
            val name = target.getAttributeNS(ANDROID, "name")
            val animator = target.getElementsByTagName("objectAnimator").elements().single()
            val startOffset = animator.getAttributeNS(ANDROID, "startOffset").ifEmpty { "0" }.toLong()
            val duration = animator.getAttributeNS(ANDROID, "duration").toLong()
            animator.getElementsByTagName("propertyValuesHolder").elements().map { holder ->
                val keyframes = holder.getElementsByTagName("keyframe").elements()
                    .sortedBy { it.getAttributeNS(ANDROID, "fraction").toFloat() }
                val first = keyframes.firstOrNull()?.androidFloat("value") ?: holder.androidFloat("valueFrom")
                val last = keyframes.lastOrNull()?.androidFloat("value") ?: holder.androidFloat("valueTo")
                AnimatedProperty(
                    target = name,
                    name = holder.getAttributeNS(ANDROID, "propertyName"),
                    first = first,
                    last = last,
                    startOffset = startOffset,
                    duration = duration,
                )
            }
        }
    }

    /** The value the static vector gives [property] of [target]; unset means the platform default. */
    private fun staticValue(target: String, property: String): Float {
        val logo = xml("drawable/splash_logo.xml")
        val element = (logo.getElementsByTagName("group").elements() + logo.getElementsByTagName("path").elements())
            .single { it.getAttributeNS(ANDROID, "name") == target }
        return element.getAttributeNS(ANDROID, property).ifEmpty { PlatformDefaults.getValue(property) }.toFloat()
    }

    private fun themeItem(name: String): String =
        xml("values/themes.xml").getElementsByTagName("style").elements()
            .single { it.getAttribute("name") == "Theme.BeamDocs.Starting" }
            .getElementsByTagName("item").elements()
            .single { it.getAttribute("name") == name }
            .textContent.trim()

    private fun splashIconAlias(directory: String): String =
        xml("$directory/splash_icon.xml").getElementsByTagName("item").elements()
            .single { it.getAttribute("name") == "splash_icon" }
            .textContent.trim()

    private fun xml(path: String) = DocumentBuilderFactory.newInstance()
        .apply { isNamespaceAware = true }
        .newDocumentBuilder()
        .parse(resDir.resolve(path))

    private fun Element.androidFloat(attribute: String): Float = getAttributeNS(ANDROID, attribute).toFloat()

    private fun org.w3c.dom.NodeList.elements(): List<Element> = (0 until length).map { item(it) as Element }

    private companion object {
        const val ANDROID = "http://schemas.android.com/apk/res/android"
        val PlatformDefaults = mapOf("translateX" to "0", "translateY" to "0", "fillAlpha" to "1")
        val resDir: File = ProductionSourceCorpus.rootDir.resolve("app/src/main/res")
    }
}
