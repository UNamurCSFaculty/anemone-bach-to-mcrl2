/***********************************************************************

 Copyright (c) 2019 Jean-Marie Jacquet and the CoordiNam Lab members
 (University of Namur, Belgium)

 Permission is hereby granted, free of charge, to any person obtaining
 a  copy of  this  software and  associated  documentation files  (the
 "Software"), to  deal in the Software  without restriction, including
 without limitation the  rights to use, copy,  modify, merge, publish,
 distribute, sublicense,  and/or sell copies  of the Software,  and to
 permit persons to whom the Software is furnished to do so, subject to
 the following conditions:
 
 The  above  copyright notice  and  this  permission notice  shall  be
 included in all copies or substantial portions of the Software.
 
 THE  SOFTWARE IS  PROVIDED "AS  IS",  WITHOUT WARRANTY  OF ANY  KIND,
 EXPRESS OR  IMPLIED, INCLUDING BUT  NOT LIMITED TO THE  WARRANTIES OF
 MERCHANTABILITY,    FITNESS   FOR    A    PARTICULAR   PURPOSE    AND
 NONINFRINGEMENT. IN NO  EVENT SHALL THE AUTHORS  OR COPYRIGHT HOLDERS
 BE LIABLE  FOR ANY CLAIM, DAMAGES  OR OTHER LIABILITY, WHETHER  IN AN
 ACTION OF  CONTRACT, TORT OR  OTHERWISE, ARISING  FROM, OUT OF  OR IN
 CONNECTION WITH  THE SOFTWARE  OR THE  USE OR  OTHER DEALINGS  IN THE
 SOFTWARE.
 
************************************************************************/


package ab_window_agents

import ab_data._
import ab_parser._
import ab_blackboard._
import ab_scene._
import tools.BachToMCRL2
import utils.Styles
import utils.PlaceholderTextArea

import java.awt.{Color, Graphics2D}
import javax.swing.BorderFactory
import javax.swing.border.TitledBorder

import scala.swing._
import scala.swing.event._


class BachToMcrl2Window(bb: ABBlackboard, scenes: ABSetOfScenes) extends Frame {

  title = "Bach → mCRL2"
  minimumSize  = new java.awt.Dimension(900, 600)
  preferredSize = new java.awt.Dimension(1000, 650)

  private val headerColor = new Color(30, 70, 130)
  private val borderColor = new Color(180, 205, 230)
  private val outputBg    = new Color(246, 250, 255)

/* ---------------- Helpers ---------------- */

  private def titledBorder(label: String) =
    BorderFactory.createTitledBorder(
      BorderFactory.createLineBorder(borderColor),
      label,
      TitledBorder.LEFT, TitledBorder.TOP,
      Styles.defaultBoldFont, headerColor)

  private def copyToClipboard(text: String): Unit = {
    val sel = new java.awt.datatransfer.StringSelection(text)
    java.awt.Toolkit.getDefaultToolkit.getSystemClipboard.setContents(sel, null)
  }


    /* ---------------- InputArea ---------------- */

  private val inputArea = new PlaceholderTextArea(15, 80, "Enter Bach code to translate...") {
    font   = Styles.monoFont
    border = Swing.EmptyBorder(8, 10, 8, 10)
  }

  private val inputScroll = new ScrollPane(inputArea) {
    minimumSize = new java.awt.Dimension(400, 200)
  }
  inputScroll.peer.setBorder(titledBorder("Bach input"))


  /* ---------------- OutputArea ---------------- */

  private val outputArea = new TextArea(15, 80) {
    editable   = false
    font       = Styles.monoFont
    background = outputBg
    border     = Swing.EmptyBorder(8, 10, 8, 10)
  }

  private val copyBtn = new Button("Copy") {
    font = Styles.defaultFont
    preferredSize = new java.awt.Dimension(70, 26)
  }

  // Header row for output: label on the left, copy button on the right
  private val outputHeader = new BorderPanel {
    opaque = false
    border = Swing.EmptyBorder(2, 4, 2, 4)
    layout(new Label("mCRL2 output") {
      font      = Styles.defaultBoldFont
      foreground = headerColor
    }) = BorderPanel.Position.West
    layout(copyBtn) = BorderPanel.Position.East
  }

  private val outputScroll = new ScrollPane(outputArea) {
    minimumSize = new java.awt.Dimension(400, 200)
  }

  private val outputPanel = new BorderPanel {
    opaque = false
    border = BorderFactory.createLineBorder(borderColor)
    layout(outputHeader) = BorderPanel.Position.North
    layout(outputScroll) = BorderPanel.Position.Center
  }


  /* ---------------- Status Label ---------------- */

  private val statusLabel = new Label(" ") {
    font      = Styles.secondaryFont
    foreground = Color.GRAY
    border    = Swing.EmptyBorder(4, 2, 4, 2)
  }


  /* ---------------- Buttons ---------------- */

  private val translateBtn = new Button("Translate") {
    font = Styles.defaultBoldFont
    preferredSize = new java.awt.Dimension(110, 34)
  }

  private val clearBtn = new Button("Clear") {
    font = Styles.defaultFont
    preferredSize = new java.awt.Dimension(80, 34)
  }

  private val buttonRow = new FlowPanel {
    opaque = false
    border = Swing.EmptyBorder(6, 0, 6, 0)
    contents += translateBtn
    contents += clearBtn
  }


  /* ---------------- Main Layout ---------------- */

  // The window is split horizontally into two resizable halves:
  //   - top half : Bach input area
  //   - bottom half : Translate/Clear buttons + mCRL2 output + status
  //
  // The divider can be dragged at any time to give more space to either side.
  // dividerLocation sets the default position (in pixels from the top).
  // With a window height of ~650px and 40px padding, 250px gives roughly equal halves.
  private val outputWithButtons = new BoxPanel(Orientation.Vertical) {
    opaque = false
    contents += buttonRow
    contents += outputPanel
    contents += statusLabel
  }

  private val splitPane = new SplitPane(Orientation.Horizontal, inputScroll, outputWithButtons) {
    dividerLocation  = 250  // equal split by default
    continuousLayout = true // panels resize live while dragging
    opaque           = false
  }

  contents = new BorderPanel {
    override def paintComponent(g: Graphics2D): Unit = {
      super.paintComponent(g)
      Styles.LinearGradientLightBlue(g, size.width, size.height)
    }
    opaque = true
    border = Swing.EmptyBorder(20, 20, 20, 20)
    layout(splitPane) = BorderPanel.Position.Center
  }


  /* ---------------- Event Handling ---------------- */

  listenTo(translateBtn, clearBtn, copyBtn)
  reactions += {

    case ButtonClicked(`translateBtn`) =>
      val code = inputArea.text.trim
      if (code.nonEmpty) {
        try {
          val parser = new AnimBachSimulParser()
          val prgm   = parser.parse_prgm(code)
          outputArea.text   = BachToMCRL2.translatePrgm(prgm)
          statusLabel.text      = "Translation successful."
          statusLabel.foreground = new Color(0, 130, 0)
        } catch {
          case e: Exception =>
            outputArea.text   = ""
            statusLabel.text      = s"/!\\ Error: ${e.getMessage}"
            statusLabel.foreground = Color.RED
        }
      }

    case ButtonClicked(`clearBtn`) =>
      inputArea.text    = ""
      outputArea.text   = ""
      statusLabel.text      = " "
      statusLabel.foreground = Color.GRAY

    case ButtonClicked(`copyBtn`) =>
      copyToClipboard(outputArea.text)
  }

  pack()
  visible = true
}
