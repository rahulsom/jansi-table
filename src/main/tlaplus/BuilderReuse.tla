---------------------------- MODULE BuilderReuse ----------------------------
EXTENDS Naturals, Sequences

VARIABLES builder, first, second, firstOutput, secondOutput, trace

vars == <<builder, first, second, firstOutput, secondOutput, trace>>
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

BuildFirst ==
  /\ first = Missing
  /\ first' = builder
  /\ trace' = Append(trace, "buildFirst")
  /\ UNCHANGED <<builder, second, firstOutput, secondOutput>>

UpdateBuilder ==
  /\ first # Missing
  /\ second = Missing
  /\ \/ /\ builder.widths = Initial.widths
        /\ builder' = [builder EXCEPT !.widths = Append(@, 2)]
        /\ trace' = Append(trace, "addColumn")
     \/ /\ builder.padding = Initial.padding
        /\ builder' = [builder EXCEPT !.padding = 2]
        /\ trace' = Append(trace, "changePadding")
     \/ /\ builder.style = Initial.style
        /\ builder' = [builder EXCEPT !.style = "borderless"]
        /\ trace' = Append(trace, "changeStyle")
     \/ /\ builder.sink = Initial.sink
        /\ builder' = [builder EXCEPT !.sink = 2]
        /\ trace' = Append(trace, "changeOutput")
  /\ UNCHANGED <<first, second, firstOutput, secondOutput>>

BuildSecond ==
  /\ builder = Updated
  /\ second = Missing
  /\ second' = builder
  /\ trace' = Append(trace, "buildSecond")
  /\ UNCHANGED <<builder, first, firstOutput, secondOutput>>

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
  /\ ~Did("renderFirst")
  /\ Write(first)
  /\ trace' = Append(trace, "renderFirst")
  /\ UNCHANGED <<builder, first, second>>

RenderSecond ==
  /\ second # Missing
  /\ ~Did("renderSecond")
  /\ Write(second)
  /\ trace' = Append(trace, "renderSecond")
  /\ UNCHANGED <<builder, first, second>>

RenderFirstAgain ==
  /\ Did("renderFirst") /\ Did("renderSecond") /\ ~Did("renderFirstAgain")
  /\ Write(first)
  /\ trace' = Append(trace, "renderFirstAgain")
  /\ UNCHANGED <<builder, first, second>>

Done == Did("renderFirstAgain")

Next ==
  \/ BuildFirst
  \/ UpdateBuilder
  \/ BuildSecond
  \/ RenderFirst
  \/ RenderSecond
  \/ RenderFirstAgain
  \/ (Done /\ UNCHANGED vars)

BuiltTablesKeepTheirSettings ==
  /\ first \in {Missing, Initial}
  /\ second \in {Missing, Updated}
  /\ LET original == <<"+", "-", "+", "NL", "|", "X", "|", "NL">>
     IN firstOutput = CASE Did("renderFirstAgain") -> original \o original
                         [] Did("renderFirst") -> original
                         [] OTHER -> <<>>
  /\ secondOutput = IF Did("renderSecond")
                    THEN <<"X", " ", " ", " ", " ", "Y", " ", "NL">> ELSE <<>>
=============================================================================
