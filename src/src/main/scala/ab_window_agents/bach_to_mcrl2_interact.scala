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
import java.io.{File, PrintWriter}
import java.nio.file.Files
import javax.swing.BorderFactory
import javax.swing.border.TitledBorder
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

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

  // Opens a file chooser filtered to .mbach files and loads the content into the input area.
  private def loadBachFile(): Unit = {
    val chooser = new JFileChooser()
    chooser.setDialogTitle("Open Bach file")
    chooser.setFileFilter(new FileNameExtensionFilter("Bach files (*.mbach)", "mbach"))
    if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
      val file = chooser.getSelectedFile
      inputArea.text     = new String(Files.readAllBytes(file.toPath))
      statusLabel.text      = s"Loaded: ${file.getName}"
      statusLabel.foreground = Color.GRAY
    }
  }

  // Opens a file chooser and saves the mCRL2 output to a .mcrl2 file.
  // Appends the .mcrl2 extension automatically if the user did not type it.
  private def saveMcrl2File(): Unit = {
    if (outputArea.text.trim.isEmpty) {
      statusLabel.text      = "/!\\ Nothing to save — translate first."
      statusLabel.foreground = Color.RED
      return
    }
    val chooser = new JFileChooser()
    chooser.setDialogTitle("Save mCRL2 file")
    chooser.setFileFilter(new FileNameExtensionFilter("mCRL2 files (*.mcrl2)", "mcrl2"))
    if (chooser.showSaveDialog(null) == JFileChooser.APPROVE_OPTION) {
      var file = chooser.getSelectedFile
      if (!file.getName.endsWith(".mcrl2")) file = new File(file.getPath + ".mcrl2")
      val writer = new PrintWriter(file)
      try { writer.write(outputArea.text) } finally { writer.close() }
      statusLabel.text      = s"Saved: ${file.getName}"
      statusLabel.foreground = new Color(0, 130, 0)
    }
  }


    /* ---------------- InputArea ---------------- */

  private val inputArea = new PlaceholderTextArea(15, 80, "Enter Bach code to translate...") {
    font   = Styles.monoFont
    border = Swing.EmptyBorder(8, 10, 8, 10)
  }

  private val loadBtn = new Button("Load .mbach") {
    font = Styles.defaultFont
    preferredSize = new java.awt.Dimension(110, 26)
  }

  // Header for the input area: title on the left, Load button on the right
  private val inputHeader = new BorderPanel {
    opaque = false
    border = Swing.EmptyBorder(2, 4, 2, 4)
    layout(new Label("Bach input") {
      font      = Styles.defaultBoldFont
      foreground = headerColor
    }) = BorderPanel.Position.West
    layout(loadBtn) = BorderPanel.Position.East
  }

  private val inputScroll = new ScrollPane(inputArea) {
    minimumSize = new java.awt.Dimension(400, 200)
  }

  private val inputPanel = new BorderPanel {
    opaque = false
    border = BorderFactory.createLineBorder(borderColor)
    layout(inputHeader) = BorderPanel.Position.North
    layout(inputScroll) = BorderPanel.Position.Center
  }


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

  private val saveBtn = new Button("Save .mcrl2") {
    font = Styles.defaultFont
    preferredSize = new java.awt.Dimension(110, 26)
  }

  // Header for the output area: title on the left, Copy and Save buttons on the right
  private val outputHeader = new BorderPanel {
    opaque = false
    border = Swing.EmptyBorder(2, 4, 2, 4)
    layout(new Label("mCRL2 output") {
      font      = Styles.defaultBoldFont
      foreground = headerColor
    }) = BorderPanel.Position.West
    layout(new FlowPanel {
      opaque = false
      contents += copyBtn
      contents += saveBtn
    }) = BorderPanel.Position.East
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


  /* ---------------- Guide panel ---------------- */

  private val guideText =
    """HOW TO USE
──────────────────────────────
Paste or type a Bach program 
in the input area, then click
Translate to generate the
corresponding mCRL2 code.

BACH PROGRAM STRUCTURE
──────────────────────────────
  set  <name> = {<elems>}.
  map  <name>: <dom> -> <dom>.
  eqn  <name>(<arg>) = <val>.
  proc <name>(<params>) =
       <body>.

COORDINATION PRIMITIVES
──────────────────────────────
  tell(t)   put tuple t
  get(t)    consume tuple t
            (blocks if absent)
  ask(t)    check presence of t
            (blocks if absent)
  nask(t)   check absence of t
            (blocks if present)

ACP OPERATORS
──────────────────────────────
  P ; Q     sequential
  P || Q    parallel
  P + Q     non-deterministic
  cond -> P guarded choice
  cond -> P <> Q
            if-then-else

SUM OPERATOR
──────────────────────────────
  sum x in D : P
  (quantified non-det. choice)

NUMERIC DOMAINS — CONVENTION
──────────────────────────────
  Always declare numeric domains
  using named constructors in 
  Bach:

    MyInteger = {zero,one,two}.

  Beacause mCRL2 does not accept 
  numeric literals as sort 
  constructors. Therefore, this 
  convention is necessary for 
  the translated code to work.

  Int is predefined in mCRL2, so
  declaring it in Bach is fine 
  but not mandatory for the 
  translation. The translator 
  will comment it out (%Int) 
  to avoid conflicts.

  Only add Int and toInt when you
  need arithmetic comparisons:

    Int = {0,1,2}.
    toInt: MyInteger -> Int.
    toInt(zero) = 0.
    toInt(one)  = 1.
    toInt(two)  = 2.

  Use toInt in conditions:
    !(toInt(x) = toInt(max))

TROUBLESHOOTING
──────────────────────────────
  If Elem contains UnknownType:
  it is possible that two sorts 
  share element names.
  Disambiguate your set decls.

  If Elem contains an expression
  like predecessor(MyInteger)
  instead of MyInteger as a field
  type: the translator inferred
  the type from a mapped value
  (e.g. tell(...,predecessor(x)))
  instead of the return sort.
  Fix: manually replace
  predecessor(MyInteger) with
  MyInteger in the Elem sort."""

  private val guideArea = new TextArea(guideText) {
    editable   = false
    font       = Styles.monoFont
    background = new Color(248, 252, 255)
    foreground = new Color(40, 55, 80)
    border     = Swing.EmptyBorder(12, 14, 12, 14)
  }

  private val guideScroll = new ScrollPane(guideArea) {
    preferredSize = new java.awt.Dimension(265, 500)
    minimumSize   = new java.awt.Dimension(230, 200)
  }
  guideScroll.peer.setBorder(titledBorder("Guide"))


  /* ---------------- Main Layout ---------------- */

  // Right side: input on top, buttons + output + status below.
  // The horizontal divider between input and output can be dragged freely.
  private val outputWithButtons = new BoxPanel(Orientation.Vertical) {
    opaque = false
    contents += buttonRow
    contents += outputPanel
    contents += statusLabel
  }

  // The horizontal SplitPane splits input (top) from output (bottom).
  // dividerLocation = 250 gives roughly equal halves at default window height.
  // continuousLayout = true means panels resize live while dragging the divider.
  private val workSplit = new SplitPane(Orientation.Horizontal, inputPanel, outputWithButtons) {
    dividerLocation  = 250
    continuousLayout = true
    opaque           = false
  }

  // The vertical SplitPane puts the guide on the left and the workspace on the right.
  private val mainSplit = new SplitPane(Orientation.Vertical, guideScroll, workSplit) {
    dividerLocation  = 275
    continuousLayout = true
    opaque           = false
  }

  contents = new BorderPanel {
    override def paintComponent(g: Graphics2D): Unit = {
      super.paintComponent(g)
      Styles.LinearGradientLightBlue(g, size.width, size.height)
    }
    opaque = true
    border = Swing.EmptyBorder(20, 20, 20, 20)
    layout(mainSplit) = BorderPanel.Position.Center
  }


  /* ---------------- Event Handling ---------------- */

  listenTo(translateBtn, clearBtn, copyBtn, saveBtn, loadBtn)
  reactions += {

    case ButtonClicked(`translateBtn`) =>
      val code = inputArea.text.trim
      if (code.nonEmpty) {
        try {
          val parser = new AnimBachSimulParser()
          val prgm   = parser.parse_prgm(code)
          outputArea.text        = BachToMCRL2.translatePrgm(prgm)
          statusLabel.text       = "Translation successful."
          statusLabel.foreground = new Color(0, 130, 0)
        } catch {
          case e: Exception =>
            outputArea.text        = ""
            statusLabel.text       = s"/!\\ Error: ${e.getMessage}"
            statusLabel.foreground = Color.RED
        }
      }

    case ButtonClicked(`clearBtn`) =>
      inputArea.text         = ""
      outputArea.text        = ""
      statusLabel.text       = " "
      statusLabel.foreground = Color.GRAY

    case ButtonClicked(`copyBtn`) => copyToClipboard(outputArea.text)
    case ButtonClicked(`saveBtn`) => saveMcrl2File()
    case ButtonClicked(`loadBtn`) => loadBachFile()
  }

  pack()
  visible = true
}
