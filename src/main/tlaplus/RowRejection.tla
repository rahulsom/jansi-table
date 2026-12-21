---------------------------- MODULE RowRejection ----------------------------
(* Checks that a row with too few or too many fields is rejected without
   changing the output, and that the next valid row still prints normally. *)
EXTENDS Naturals, Sequences

VARIABLES columnCount, rejectedCount, calls, attemptedCounts, attemptedMarkers, output, outcomes, complete

TypeOK ==
  /\ columnCount \in 1..3
  /\ rejectedCount \in 0..4
  /\ calls \in 0..3
  /\ attemptedCounts \in Seq(Nat)
  /\ attemptedMarkers \in Seq(STRING)
  /\ output \in Seq(STRING)
  /\ outcomes \in Seq(STRING)
  /\ complete \in BOOLEAN

vars == <<columnCount, rejectedCount, calls, attemptedCounts, attemptedMarkers, output, outcomes, complete>>

Init ==
  /\ columnCount \in 1..3
  /\ rejectedCount \in (0..4) \ {columnCount}
  /\ calls = 0
  /\ attemptedCounts = <<>>
  /\ attemptedMarkers = <<>>
  /\ complete = FALSE
  /\ output = <<>>
  /\ outcomes = <<>>

Next ==
  \/ /\ calls < 3
     /\ LET count == IF calls = 1 THEN rejectedCount ELSE columnCount
            marker == <<"A", "X", "B">>[calls + 1]
            accepted == count = columnCount
        IN /\ attemptedCounts' = Append(attemptedCounts, count)
           /\ attemptedMarkers' = Append(attemptedMarkers, marker)
           /\ output' = IF accepted THEN Append(output, marker) ELSE output
           /\ outcomes' = Append(outcomes, IF accepted THEN "ACCEPTED" ELSE "REJECTED")
     /\ calls' = calls + 1
     /\ complete' = (calls' = 3)
     /\ UNCHANGED <<columnCount, rejectedCount>>
  \/ /\ calls = 3
     /\ UNCHANGED vars

Spec == Init /\ [][Next]_vars

RejectedRowLeavesOutputUnchanged ==
  /\ complete = (calls = 3)
  /\ output = CASE calls = 0 -> <<>>
                 [] calls = 3 -> <<"A", "B">>
                 [] OTHER -> <<"A">>
  /\ outcomes = SubSeq(<<"ACCEPTED", "REJECTED", "ACCEPTED">>, 1, calls)
=============================================================================
