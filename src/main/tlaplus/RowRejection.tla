---------------------------- MODULE RowRejection ----------------------------
EXTENDS Naturals, Sequences

VARIABLES columnCount, rejectedCount, calls, output, outcomes

vars == <<columnCount, rejectedCount, calls, output, outcomes>>

Init ==
  /\ columnCount \in 1..3
  /\ rejectedCount \in (0..4) \ {columnCount}
  /\ calls = 0
  /\ output = <<>>
  /\ outcomes = <<>>

Next ==
  \/ /\ calls < 3
     /\ LET count == IF calls = 1 THEN rejectedCount ELSE columnCount
            accepted == count = columnCount
        IN /\ output' = IF accepted THEN Append(output, IF calls = 0 THEN "A" ELSE "B") ELSE output
           /\ outcomes' = Append(outcomes, IF accepted THEN "accepted" ELSE "rejected")
     /\ calls' = calls + 1
     /\ UNCHANGED <<columnCount, rejectedCount>>
  \/ /\ calls = 3
     /\ UNCHANGED vars

RejectedRowLeavesOutputUnchanged ==
  /\ output = CASE calls = 0 -> <<>>
                 [] calls = 3 -> <<"A", "B">>
                 [] OTHER -> <<"A">>
  /\ outcomes = SubSeq(<<"accepted", "rejected", "accepted">>, 1, calls)
=============================================================================
