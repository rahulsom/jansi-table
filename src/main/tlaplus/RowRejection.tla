---------------------------- MODULE RowRejection ----------------------------
EXTENDS Naturals, Sequences

VARIABLES columnCount, rejectedCount, calls, output, outcomes, complete

TypeOK ==
  /\ columnCount \in 1..3
  /\ rejectedCount \in 0..4
  /\ calls \in 0..3
  /\ output \in Seq(STRING)
  /\ outcomes \in Seq(STRING)
  /\ complete \in BOOLEAN

vars == <<columnCount, rejectedCount, calls, output, outcomes, complete>>

Init ==
  /\ columnCount \in 1..3
  /\ rejectedCount \in (0..4) \ {columnCount}
  /\ calls = 0
  /\ complete = FALSE
  /\ output = <<>>
  /\ outcomes = <<>>

Next ==
  \/ /\ calls < 3
     /\ LET count == IF calls = 1 THEN rejectedCount ELSE columnCount
            accepted == count = columnCount
        IN /\ output' = IF accepted THEN Append(output, IF calls = 0 THEN "A" ELSE "B") ELSE output
           /\ outcomes' = Append(outcomes, IF accepted THEN "ACCEPTED" ELSE "REJECTED")
     /\ calls' = calls + 1
     /\ complete' = (calls' = 3)
     /\ UNCHANGED <<columnCount, rejectedCount>>
  \/ /\ calls = 3
     /\ UNCHANGED vars

RejectedRowLeavesOutputUnchanged ==
  /\ complete = (calls = 3)
  /\ output = CASE calls = 0 -> <<>>
                 [] calls = 3 -> <<"A", "B">>
                 [] OTHER -> <<"A">>
  /\ outcomes = SubSeq(<<"ACCEPTED", "REJECTED", "ACCEPTED">>, 1, calls)
=============================================================================
