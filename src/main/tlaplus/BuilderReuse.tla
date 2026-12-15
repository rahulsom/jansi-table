---------------------------- MODULE BuilderReuse ----------------------------
EXTENDS Sequences

VARIABLES builderLayout, firstLayout, secondLayout, firstRendered, secondRendered, trace

InitialLayout == <<1>>
AddedWidth == 2
ExtendedLayout == Append(InitialLayout, AddedWidth)
Empty == <<>>
vars == <<builderLayout, firstLayout, secondLayout, firstRendered, secondRendered, trace>>

Init ==
  /\ builderLayout = InitialLayout
  /\ firstLayout = Empty
  /\ secondLayout = Empty
  /\ firstRendered = Empty
  /\ secondRendered = Empty
  /\ trace = Empty

BuildFirst ==
  /\ firstLayout = Empty
  /\ firstLayout' = builderLayout
  /\ trace' = Append(trace, "buildFirst")
  /\ UNCHANGED <<builderLayout, secondLayout, firstRendered, secondRendered>>

AddColumn ==
  /\ firstLayout # Empty
  /\ builderLayout = InitialLayout
  /\ builderLayout' = Append(builderLayout, AddedWidth)
  /\ trace' = Append(trace, "addColumn")
  /\ UNCHANGED <<firstLayout, secondLayout, firstRendered, secondRendered>>

BuildSecond ==
  /\ builderLayout = ExtendedLayout
  /\ secondLayout = Empty
  /\ secondLayout' = builderLayout
  /\ trace' = Append(trace, "buildSecond")
  /\ UNCHANGED <<builderLayout, firstLayout, firstRendered, secondRendered>>

RenderFirst ==
  /\ firstLayout # Empty
  /\ firstRendered = Empty
  /\ firstRendered' = firstLayout
  /\ trace' = Append(trace, "renderFirst")
  /\ UNCHANGED <<builderLayout, firstLayout, secondLayout, secondRendered>>

RenderSecond ==
  /\ secondLayout # Empty
  /\ secondRendered = Empty
  /\ secondRendered' = secondLayout
  /\ trace' = Append(trace, "renderSecond")
  /\ UNCHANGED <<builderLayout, firstLayout, secondLayout, firstRendered>>

Done == firstRendered # Empty /\ secondRendered # Empty

Next ==
  \/ BuildFirst
  \/ AddColumn
  \/ BuildSecond
  \/ RenderFirst
  \/ RenderSecond
  \/ (Done /\ UNCHANGED vars)

BuiltTablesKeepTheirLayouts ==
  /\ firstLayout \in {Empty, InitialLayout}
  /\ secondLayout \in {Empty, ExtendedLayout}
  /\ firstRendered \in {Empty, InitialLayout}
  /\ secondRendered \in {Empty, ExtendedLayout}
=============================================================================
