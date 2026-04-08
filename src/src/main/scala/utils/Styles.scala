package utils

import java.awt.Color
import java.awt.Font
import java.awt.Graphics2D
import scala.swing.BorderPanel
import scala.swing.Swing

object Styles {
    // Colors
    val blueBackground: Color = new Color(219, 242, 255)
    val greenBackground: Color = new Color(176, 255, 226)
    val redBackground: Color = new Color(255, 176, 176)
    val pinkBackground: Color = new Color(255, 204, 255)

    def LinearGradientLightBlue(g: Graphics2D, width: Int, height: Int): Unit = {
      val gradient = new java.awt.GradientPaint(
         0, 0, new Color(242, 251, 255),
         width, height, new Color(190, 220, 255)
      )
      g.setPaint(gradient)
      g.fillRect(0, 0, width, height)
   }

   def LinearGradientPink(g: Graphics2D, width: Int, height: Int): Unit = {
      val gradient = new java.awt.GradientPaint(
         0, 0, new Color(255, 240, 255),
         width, height, new Color(255, 204, 255)
      )
      g.setPaint(gradient)
      g.fillRect(0, 0, width, height)
   }

   def LinearGradientRed(g: Graphics2D, width: Int, height: Int): Unit = {
      val gradient = new java.awt.GradientPaint(
         0, 0, new Color(255, 220, 220),
         width, height, new Color(255, 176, 176)
      )
      g.setPaint(gradient)
      g.fillRect(0, 0, width, height)
   }

   def LinearGradientGreen(g: Graphics2D, width: Int, height: Int): Unit = {
      val gradient = new java.awt.GradientPaint(
         0, 0, new Color(230, 255, 250),
         width, height, new Color(176, 255, 226)
      )
      g.setPaint(gradient)
      g.fillRect(0, 0, width, height)
   }

    // Policies
    val titleFont: Font = new Font("Arial", Font.BOLD, 17)
    val defaultFont: Font = new Font("Arial", Font.PLAIN, 13)
    val defaultBoldFont     = new Font("Segoe UI", Font.BOLD, 13)
    val monoFont = new Font("Monospaced", Font.PLAIN, 12)
    val secondaryFont: Font = new Font("Arial", Font.ITALIC, 11)
    val warningFont: Font = new Font("Arial", Font.BOLD, 11)

}