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

import java.awt.{Color, Font, Graphics2D}
import javax.swing.BorderFactory
import javax.swing.border.TitledBorder
import utils.Styles
import utils.PlaceholderTextArea
import tools.ProofTranslation

import scala.swing._
import scala.swing.event._

class ProofTranslationWindow extends Frame {

  title = "Proof Translation — Bach → mCRL2"
  minimumSize = new java.awt.Dimension(1100, 700)
  preferredSize = new java.awt.Dimension(1200, 760)


  /* Translation logic lives in tools.ProofTranslation */


  /* ---------------- Guide text ---------------- */

  private val guideText =
    """HOW TO USE
──────────────────────────────
This tool translates Bach temporal
properties into the mCRL2 artifacts
needed for verification.

SUPPORTED OPERATORS
──────────────────────────────
  Reach <pred>
  Next  <pred>
  (<pred1>) Until (<pred2>)

PREDICATE SYNTAX
──────────────────────────────
  #tuple_name op value

  Operators:  =  >=  <=  >  <

  Single predicate:
    #a=1
    #success>=2
    #request_one=0

  Composed predicates:
    #a=1 & #b=2      (AND)
    #a=1 | #b=2      (OR)
    #a=1 & #b=0 | #c>=1
    (&  has higher precedence than |)

EXAMPLES
──────────────────────────────
  Reach #success=1

  Next #request=0

  (#a=1) Until (#b>=2)

  Reach #success=1 & #failure=0

WHAT IS GENERATED
──────────────────────────────
  act
    BB_-prefixed observable action.
    Add it to the act block.

  proc Blackboard branch
    New branch to add inside the
    Blackboard process. It fires
    the action when the predicate
    holds on the shared space.

  allow
    Action name(s) to add to the
    allow set in the init block.

  μ-calculus formula
    Complete formula to verify
    with pbes2bool.

HOW TO APPLY (step by step)
──────────────────────────────
  1. Write your Bach property
     in the input field.

  2. Click Translate.

  3. Copy the act line into
     your mCRL2 act block.

  4. Copy the Blackboard branch
     into the Blackboard process,
     after the existing branches.

  5. Add the action name(s) to
     the allow set in init.

  6. Create a properties file 
      and add the formula to it 
      before clicking 
      "save and parse".
      """


  /* ---------------- Style Helper ---------------- */

  private val headerColor = new Color(30, 70, 130)
  private val borderColor = new Color(180, 205, 230)
  private val outputBg    = new Color(246, 250, 255)

  private def titledBorder(label: String) =
    BorderFactory.createTitledBorder(
      BorderFactory.createLineBorder(borderColor),
      label,
      TitledBorder.LEFT, TitledBorder.TOP,
      Styles.defaultBoldFont, headerColor)

  private def outputArea() = new TextArea(5, 40) {
    editable  = false
    font = Styles.monoFont
    background = outputBg
    border = Swing.EmptyBorder(6, 8, 6, 8)
    lineWrap = true
    wordWrap = true
  }

  private def copyToClipboard(text: String): Unit = {
    val sel = new java.awt.datatransfer.StringSelection(text)
    java.awt.Toolkit.getDefaultToolkit.getSystemClipboard.setContents(sel, null)
  }

  private def wrappedOutput(area: TextArea, label: String): Component = {
    val copyBtn = new Button("Copy") {
      font = Styles.defaultFont
      preferredSize = new java.awt.Dimension(58, 22)
    }
    listenTo(copyBtn)
    reactions += {
      case ButtonClicked(`copyBtn`) => copyToClipboard(area.text)
    }

    val header = new BorderPanel {
      opaque = false
      border = Swing.EmptyBorder(2, 4, 2, 4)
      layout(new Label(label) {
        font = Styles.defaultBoldFont
        foreground = headerColor
      }) = BorderPanel.Position.West
      layout(copyBtn) = BorderPanel.Position.East
    }

    val sp = new ScrollPane(area) {
      minimumSize = new java.awt.Dimension(200, 100)
    }

    val panel = new BorderPanel {
      opaque = false
      border = BorderFactory.createLineBorder(borderColor)
      layout(header) = BorderPanel.Position.North
      layout(sp) = BorderPanel.Position.Center
    }
    panel
  }


  /* ---------------- UI components ---------------- */

  private val inputArea = new PlaceholderTextArea(30, 60, "Enter the property to translate") {
    font = Styles.monoFont
    border = Swing.EmptyBorder(6, 8, 6, 8)
  }

  private val outAct     = outputArea()
  private val outBB      = outputArea()
  private val outAllow   = outputArea()
  private val outFormula = outputArea()

  private val translateBtn = new Button("Translate") {
    font = Styles.defaultBoldFont
    preferredSize = new java.awt.Dimension(120, 34)
  }

  private val clearBtn = new Button("Clear") {
    font = Styles.defaultFont
    preferredSize = new java.awt.Dimension(80, 34)
  }


  /* ---------------- Guide panel ---------------- */

  private val guideArea = new TextArea(guideText) {
    editable = false
    font = Styles.monoFont
    background = new Color(248, 252, 255)
    foreground = new Color(40, 55, 80)
    border = Swing.EmptyBorder(12, 14, 12, 14)
  }

  private val guideScroll = new ScrollPane(guideArea) {
    preferredSize = new java.awt.Dimension(295, 600)
    minimumSize = new java.awt.Dimension(250, 300)
  }
  guideScroll.peer.setBorder(titledBorder("Guide"))


  /* ---------------- Workspace ---------------- */
  private val inputLabel = new Label("Bach temporal property") {
    font = Styles.defaultBoldFont
    foreground = headerColor
    horizontalAlignment = Alignment.Left
    border = Swing.EmptyBorder(0, 0, 4, 0)
  }

  private val inputScroll = new ScrollPane(inputArea) {
    minimumSize = new java.awt.Dimension(400, 80)
  }
  inputScroll.peer.setBorder(BorderFactory.createLineBorder(borderColor))

  private val inputSection = new BorderPanel {
    opaque = false
    border = Swing.EmptyBorder(0, 0, 8, 0)
    layout(inputLabel) = BorderPanel.Position.North
    layout(inputScroll) = BorderPanel.Position.Center
  }

  private val exampleBtn = new Button("Example") {
    font = Styles.defaultFont
    preferredSize = new java.awt.Dimension(90, 34)
  }

  private val buttonRow = new FlowPanel {
    opaque = false
    border = Swing.EmptyBorder(0, 0, 10, 0)
    contents += translateBtn
    contents += clearBtn
    contents += exampleBtn
  }

  private val outputGrid = new GridPanel(2, 2) {
    opaque = false
    vGap = 8
    hGap = 8
    contents += wrappedOutput(outAct,"act — declare this action")
    contents += wrappedOutput(outBB,"proc Blackboard — branch to add")
    contents += wrappedOutput(outAllow,"allow — action(s) to add")
    contents += wrappedOutput(outFormula,"μ-calculus formula")
  }

  private val workspace = new BoxPanel(Orientation.Vertical) {
    opaque = false
    border = Swing.EmptyBorder(15, 15, 15, 10)
    contents += inputSection
    contents += buttonRow
    contents += outputGrid
  }


  /* ---------------- Main layout ---------------- */

  private val splitPane = new SplitPane(Orientation.Vertical, guideScroll, workspace) {
    dividerLocation = 305
    continuousLayout = true
    opaque = false
  }

  contents = new BorderPanel {
    override def paintComponent(g: Graphics2D): Unit = {
      super.paintComponent(g)
      Styles.LinearGradientLightBlue(g, size.width, size.height)
    }
    opaque = true
    border = Swing.EmptyBorder(15, 15, 15, 15)
    layout(splitPane) = BorderPanel.Position.Center
  }


  /* ---------------- Reactions ---------------- */

  listenTo(translateBtn, clearBtn, exampleBtn)
  reactions += {

    // Translate the input Bach Temporal property into mCRL2 artifacts, and display them in the output areas.
    case ButtonClicked(`translateBtn`) =>
      val input = inputArea.text.trim
      if (input.nonEmpty) {
        val r = ProofTranslation.translate(input)
        outAct.text     = r.act
        outBB.text      = r.bbBranch
        outAllow.text   = r.allow
        outFormula.text = r.formula
      }

    // Clear all fields.
    case ButtonClicked(`clearBtn`) =>
      inputArea.text  = ""
      outAct.text     = ""
      outBB.text      = ""
      outAllow.text   = ""
      outFormula.text = ""

    // To guide the user, show an example of how we need to apply the translation to a base mCRL2 model, and what the generated artifacts look like.
    case ButtonClicked(`exampleBtn`) =>
      showExampleDialog()
  }


  private def showExampleDialog(): Unit = {
    val beforeText =
      """|% Base mCRL2 model (generated from Bach)
         |% A simple agent that repeatedly puts requests on the blackboard.
         |
         |act
         |    tell, get, ask, nask: Elem;
         |    tb, gb, ab, nab: Elem;
         |    Told, Got, Asked, Nasked: Elem;
         |
         |proc
         |    Blackboard(myBB: BB) =
         |        sum x: Elem. tb(x) . Blackboard(myBB + {x:1}) +
         |        sum x: Elem. (count(x,myBB) > 0) -> gb(x) . Blackboard(myBB - {x:1}) +
         |        sum x: Elem. (count(x,myBB) > 0) -> ab(x) . Blackboard(myBB) +
         |        sum x: Elem. (count(x,myBB) == 0) -> nab(x) . Blackboard(myBB);
         |
         |    Producer() =
         |        tell(request) .
         |        Producer();
         |
         |init
         |    allow({Told, Got, Asked, Nasked},
         |        comm({
         |            tb|tell -> Told,
         |            gb|get  -> Got,
         |            ab|ask  -> Asked,
         |            nab|nask -> Nasked
         |        },
         |        Blackboard({:}) || Producer()
         |        )
         |    );""".stripMargin

    // To proove our tool works, we really translate a property in the example
    // It can be interesting to improve the tool to combine a recently translated bach program with a translated property
    val propertyText = "Reach #request=1"
    val r = ProofTranslation.translate(propertyText)

    val afterText =
      s"""|% After applying: $propertyText
          |
          |act
          |    tell, get, ask, nask: Elem;
          |    tb, gb, ab, nab: Elem;
          |    Told, Got, Asked, Nasked: Elem;
          |    ${r.act}                          % <-- added
          |
          |proc
          |    Blackboard(myBB: BB) =
          |        sum x: Elem. tb(x) . Blackboard(myBB + {x:1}) +
          |        sum x: Elem. (count(x,myBB) > 0) -> gb(x) . Blackboard(myBB - {x:1}) +
          |        sum x: Elem. (count(x,myBB) > 0) -> ab(x) . Blackboard(myBB) +
          |        sum x: Elem. (count(x,myBB) == 0) -> nab(x) . Blackboard(myBB) +
          |        ${r.bbBranch};               % <-- added
          |
          |    Producer() =
          |        tell(request) .
          |        Producer();
          |
          |init
          |    allow({Told, Got, Asked, Nasked, ${r.allow}},  % <-- added
          |        comm({
          |            tb|tell -> Told,
          |            gb|get  -> Got,
          |            ab|ask  -> Asked,
          |            nab|nask -> Nasked
          |        },
          |        Blackboard({:}) || Producer()
          |        )
          |    );
          |
          |% Formula to verify (save in a property file):
          |%   ${r.formula}""".stripMargin


    def codeArea(content: String) = new TextArea(content) {
      editable   = false
      font       = Styles.monoFont
      background = outputBg
      border     = Swing.EmptyBorder(8, 10, 8, 10)
    }

    val beforeArea = codeArea(beforeText)
    val afterArea  = codeArea(afterText)

    val beforePanel = new ScrollPane(beforeArea)
    beforePanel.peer.setBorder(titledBorder("Before — base model"))

    val afterPanel = new ScrollPane(afterArea)
    afterPanel.peer.setBorder(titledBorder(s"After — with «$propertyText» applied"))

    val split = new SplitPane(Orientation.Vertical, beforePanel, afterPanel) {
      dividerLocation  = 480
      continuousLayout = true
    }

    val dialog = new Frame {
      title            = s"Example — $propertyText"
      minimumSize      = new java.awt.Dimension(1000, 600)
      preferredSize    = new java.awt.Dimension(1100, 650)
      contents = new BorderPanel {
        override def paintComponent(g: Graphics2D): Unit = {
          super.paintComponent(g)
          Styles.LinearGradientLightBlue(g, size.width, size.height)
        }
        opaque = true
        border = Swing.EmptyBorder(12, 12, 12, 12)
        layout(split) = BorderPanel.Position.Center
      }
    }
    dialog.pack()
    dialog.visible = true
  }

  pack()
  visible = true
}
