---------------------------- MODULE BuilderReuse ----------------------------
(* Checks that each table keeps the columns, padding, border style, and output
   stream it was built with, even when the same builder is changed and reused.
   The two tables can print in either order and still use their own settings. *)
EXTENDS Naturals, Sequences

VARIABLES builder, first, second, firstOutput, secondOutput, trace, complete

BindingTypeOK ==
  /\ firstOutput \in Seq(STRING)
  /\ secondOutput \in Seq(STRING)
  /\ trace \in Seq(STRING)
  /\ complete \in BOOLEAN

vars == <<builder, first, second, firstOutput, secondOutput, trace, complete>>
Initial == [widths |-> <<1>>, padding |-> 0, style |-> "basic", sink |-> 1]
Updated == [widths |-> <<1, 2>>, padding |-> 2, style |-> "borderless", sink |-> 2]
Missing == [widths |-> <<>>, padding |-> 0, style |-> "basic", sink |-> 0]

Init ==
  /\ builder = Initial
  /\ first = Missing
  /\ second = Missing
  /\ firstOutput = <<>>
  /\ secondOutput = <<>>
  /\ trace = <<>>
  /\ complete = FALSE

BuildFirst ==
  /\ first = Missing
  /\ first' = builder
  /\ trace' = Append(trace, "BUILD_FIRST")
  /\ UNCHANGED <<builder, second, firstOutput, secondOutput, complete>>

UpdateBuilder ==
  /\ first # Missing
  /\ second = Missing
  /\ \/ /\ builder.widths = Initial.widths
        /\ builder' = [builder EXCEPT !.widths = Append(@, 2)]
        /\ trace' = Append(trace, "ADD_COLUMN")
     \/ /\ builder.padding = Initial.padding
        /\ builder' = [builder EXCEPT !.padding = 2]
        /\ trace' = Append(trace, "CHANGE_PADDING")
     \/ /\ builder.style = Initial.style
        /\ builder' = [builder EXCEPT !.style = "borderless"]
        /\ trace' = Append(trace, "CHANGE_STYLE")
     \/ /\ builder.sink = Initial.sink
        /\ builder' = [builder EXCEPT !.sink = 2]
        /\ trace' = Append(trace, "CHANGE_OUTPUT")
  /\ UNCHANGED <<first, second, firstOutput, secondOutput, complete>>

BuildSecond ==
  /\ builder = Updated
  /\ second = Missing
  /\ second' = builder
  /\ trace' = Append(trace, "BUILD_SECOND")
  /\ UNCHANGED <<builder, first, firstOutput, secondOutput, complete>>

RECURSIVE Join(_, _)
Join(parts, gap) ==
  IF Len(parts) = 1 THEN Head(parts)
  ELSE Head(parts) \o gap \o Join(Tail(parts), gap)

Repeat(glyph, count) == [i \in 1..count |-> glyph]

Render(config) ==
  LET columns == DOMAIN config.widths
      markers == <<"X", "Y">>
      pad == Repeat(" ", config.padding)
      cells == [i \in columns |-> <<markers[i]>> \o Repeat(" ", config.widths[i] - 1)]
      segments == [i \in columns |-> Repeat("-", config.widths[i] + 2 * config.padding)]
  IN IF config.style = "basic"
     THEN <<"+">> \o Join(segments, <<"+">>) \o <<"+", "NL">>
          \o <<"|">> \o pad \o Join(cells, pad \o <<"|">> \o pad) \o pad \o <<"|", "NL">>
     ELSE Join(cells, pad \o pad) \o <<"NL">>

Write(config) ==
  /\ firstOutput' = IF config.sink = 1 THEN firstOutput \o Render(config) ELSE firstOutput
  /\ secondOutput' = IF config.sink = 2 THEN secondOutput \o Render(config) ELSE secondOutput

Did(action) == \E i \in DOMAIN trace : trace[i] = action

RenderFirst ==
  /\ first # Missing
  /\ ~Did("RENDER_FIRST")
  /\ Write(first)
  /\ trace' = Append(trace, "RENDER_FIRST")
  /\ UNCHANGED <<builder, first, second, complete>>

RenderSecond ==
  /\ second # Missing
  /\ ~Did("RENDER_SECOND")
  /\ Write(second)
  /\ trace' = Append(trace, "RENDER_SECOND")
  /\ UNCHANGED <<builder, first, second, complete>>

RenderFirstAgain ==
  /\ Did("RENDER_FIRST") /\ Did("RENDER_SECOND") /\ ~Did("RENDER_FIRST_AGAIN")
  /\ Write(first)
  /\ trace' = Append(trace, "RENDER_FIRST_AGAIN")
  /\ complete' = TRUE
  /\ UNCHANGED <<builder, first, second>>

Next ==
  \/ BuildFirst
  \/ UpdateBuilder
  \/ BuildSecond
  \/ RenderFirst
  \/ RenderSecond
  \/ RenderFirstAgain
  \/ (complete /\ UNCHANGED vars)

BuiltTablesKeepTheirSettings ==
  /\ complete = Did("RENDER_FIRST_AGAIN")
  /\ first \in {Missing, Initial}
  /\ second \in {Missing, Updated}
  /\ LET original == <<"+", "-", "+", "NL", "|", "X", "|", "NL">>
     IN firstOutput = CASE Did("RENDER_FIRST_AGAIN") -> original \o original
                         [] Did("RENDER_FIRST") -> original
                         [] OTHER -> <<>>
  /\ secondOutput = IF Did("RENDER_SECOND")
                    THEN <<"X", " ", " ", " ", " ", "Y", " ", "NL">> ELSE <<>>
=============================================================================
