------------------------- MODULE RowRejectionProofs -------------------------
(* Proves that the row rejection model produces the expected output and accepts
   or rejects each row as expected, from the initial state through every step. *)
EXTENDS RowRejection, TLAPS

InductiveInvariant ==
  /\ rejectedCount # columnCount
  /\ calls \in 0..3
  /\ RejectedRowLeavesOutputUnchanged

THEOREM RejectedRowsPreserveOutput == Spec => []RejectedRowLeavesOutputUnchanged
<1>1. Init => InductiveInvariant
  BY SMT DEF Init, InductiveInvariant, RejectedRowLeavesOutputUnchanged
<1>2. InductiveInvariant /\ [Next]_vars => InductiveInvariant'
  <2>1. ASSUME InductiveInvariant, [Next]_vars
        PROVE InductiveInvariant'
    <3>1. USE InductiveInvariant, [Next]_vars
    <3>2. CASE calls = 0
      BY <3>2, SMT DEF Next, vars, InductiveInvariant, RejectedRowLeavesOutputUnchanged
    <3>3. CASE calls = 1
      BY <3>3, SMT DEF Next, vars, InductiveInvariant, RejectedRowLeavesOutputUnchanged
    <3>4. CASE calls = 2
      BY <3>4, SMT DEF Next, vars, InductiveInvariant, RejectedRowLeavesOutputUnchanged
    <3>5. CASE calls = 3
      BY <3>5, SMT DEF Next, vars, InductiveInvariant, RejectedRowLeavesOutputUnchanged
    <3> QED
      BY <3>2, <3>3, <3>4, <3>5, SMT DEF InductiveInvariant
  <2> QED BY <2>1
<1>3. InductiveInvariant => RejectedRowLeavesOutputUnchanged
  BY DEF InductiveInvariant
<1> QED BY <1>1, <1>2, <1>3, PTL DEF Spec
=============================================================================
