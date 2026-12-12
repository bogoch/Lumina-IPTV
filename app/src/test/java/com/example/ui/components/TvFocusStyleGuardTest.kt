package com.example.ui.components

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the shared TV focus style. luminaInteractive zooms what comes after it, so a
 * background/border/clip placed BEFORE it in the same modifier chain stays unzoomed and
 * the focus ring no longer matches the item ("box inside the ring" on TV). It also must
 * not draw a shadow again (a dark box shows through see-through items).
 */
class TvFocusStyleGuardTest {

    private val sourceRoot = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }

    private val chainLine = Regex("""^\s*(\.|\}|Modifier\b|if \(|\} else)""")
    private val decoration = Regex("""\.(background|border|clip|shadow)\(""")

    @Test
    fun noDecorationBeforeLuminaInteractive() {
        val offenders = mutableListOf<String>()
        sourceRoot.walkTopDown().filter { it.extension == "kt" }.forEach { file ->
            val lines = file.readLines()
            lines.forEachIndexed { index, line ->
                if (!line.contains(".luminaInteractive(") || line.contains("fun Modifier.")) return@forEachIndexed
                var j = index - 1
                while (j >= 0 && chainLine.containsMatchIn(lines[j])) {
                    if (decoration.containsMatchIn(lines[j])) {
                        offenders += "${file.name}:${j + 1}: ${lines[j].trim()}"
                    }
                    j--
                }
            }
        }
        assertTrue(
            "Move these after .luminaInteractive(...) (it already clips to its shape):\n" +
                offenders.joinToString("\n"),
            offenders.isEmpty()
        )
    }

    @Test
    fun focusStyleHasNoShadow() {
        val source = File(sourceRoot, "com/example/ui/components/TvFocusModifiers.kt").readText()
        assertTrue("luminaInteractive must not draw a focus shadow", !source.contains(".shadow("))
    }
}
