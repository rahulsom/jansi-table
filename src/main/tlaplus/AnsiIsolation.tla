---------------------------- MODULE AnsiIsolation ----------------------------
(* Checks that color, bold, and reset codes affect only the cell that uses them.
   The codes leave the visible text, borders, and spacing intact, and styling
   does not carry over to the next cell, the next row, or text after the table. *)
EXTENDS Naturals, Sequences

VARIABLES bordered, styledColumn, codes, visible, styles

TypeOK ==
  /\ bordered \in BOOLEAN
  /\ styledColumn \in 1..2
  /\ codes \in Seq(STRING)
  /\ visible \in Seq(STRING)
  /\ styles \in Seq(STRING)

FieldCodes == {"red", "bold", "reset"}

Style(color, bold) ==
  IF bold THEN
    CASE color = "red" -> "red+bold"
      [] color = "black" -> "black+bold"
      [] OTHER -> "bold"
  ELSE color

RECURSIVE Paint(_, _, _)
Paint(tokens, color, bold) ==
  IF Len(tokens) = 0 THEN <<>>
  ELSE LET token == Head(tokens)
           rest == Tail(tokens)
       IN CASE token = "reset" -> Paint(rest, "default", FALSE)
            [] token = "bold" -> Paint(rest, color, TRUE)
            [] token \in {"red", "black"} -> Paint(rest, token, bold)
            [] OTHER -> <<[glyph |-> token, style |-> Style(color, bold)]>> \o Paint(rest, color, bold)

Separator == <<"black", "|", "reset">>

RenderRow(first, second) ==
  IF bordered
  THEN Separator \o <<" ">> \o first \o <<" ", " ">> \o Separator
                 \o <<" ">> \o second \o <<" ">> \o Separator \o <<"NL">>
  ELSE first \o <<" ", " ", " ">> \o second \o <<"NL">>

Init ==
  /\ bordered \in BOOLEAN
  /\ styledColumn \in 1..2
  /\ codes \in UNION {[1..n -> FieldCodes] : n \in 0..3}
  /\ LET Cell(i, marker) == IF i = styledColumn /\ Len(codes) > 0
                            THEN codes \o <<marker, "reset">> ELSE <<marker>>
         painted == Paint(RenderRow(Cell(1, "A"), Cell(2, "B"))
                            \o RenderRow(<<"C">>, <<"D">>) \o <<"!">>,
                          "default", FALSE)
     IN /\ visible = [i \in 1..Len(painted) |-> painted[i].glyph]
        /\ styles = [i \in 1..Len(painted) |-> painted[i].style]

Next == UNCHANGED <<bordered, styledColumn, codes, visible, styles>>

FieldStyle ==
  LET active == {codes[i] : i \in {j \in 1..Len(codes) :
                  \A k \in j..Len(codes) : codes[k] # "reset"}}
  IN Style(IF "red" \in active THEN "red" ELSE "default", "bold" \in active)

ExpectedRowStyles(first, second) ==
  IF bordered
  THEN <<"black", "default", first, "default", "default", "black",
         "default", second, "default", "black", "default">>
  ELSE <<first, "default", "default", "default", second, "default">>

StylesStayLocal ==
  /\ visible = (IF bordered
       THEN <<"|", " ", "A", " ", " ", "|", " ", "B", " ", "|", "NL",
               "|", " ", "C", " ", " ", "|", " ", "D", " ", "|", "NL", "!">>
       ELSE <<"A", " ", " ", " ", "B", "NL", "C", " ", " ", " ", "D", "NL", "!">>)
  /\ styles = ExpectedRowStyles(IF styledColumn = 1 THEN FieldStyle ELSE "default",
                               IF styledColumn = 2 THEN FieldStyle ELSE "default")
               \o ExpectedRowStyles("default", "default") \o <<"default">>
=============================================================================
