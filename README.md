# anemone-bach-to-mcrl2

Automated translation framework from **Bach** to **mCRL2**.

This repository accompanies the paper:

> **Modelling Shared-Space Coordination in mCRL2: A Bach-to-mCRL2 Translation Framework**  
> Corentin Reuther, Jean-Marie Jacquet  
> University of Namur  
>{corentin.reuther, jean-marie.jacquet}@unamur.be

---

## Motivation

Bach is a Linda-inspired coordination language based on ACP, designed to model
decoupled interaction between concurrent agents through a shared tuple space.
While existing tools such as **Anemone** support reachability-based analysis of Bach programs, they are constrained when it comes to expressing temporal properties such as:

- liveness (e.g. *every request is eventually served*),
- safety invariants over shared data,
- absence of silent message loss.

This project bridges that gap by providing an **automated translation from Bach to mCRL2**, making the shared tuple space explicit and enabling verification with mCRL2’s μ-calculus model checker.

---

## Key Contributions

- Automated Bach -> mCRL2 translation
- Explicit modeling of the shared tuple space as a `Blackboard` process and its associated primitives:`tell`, `get`, `ask`, `nask`
- The translation is semantics-preserving by construction:
  - Coordination primitives: `tell`, `get`, `ask`, `nask` synchronize with the explicit Blackboard, ensuring the operational effect on the tuple space is identical.
  - ACP operators:
    - Sequential composition `;` -> mCRL2: `.`
    - Parallel composition `||` -> mCRL2: `||`
    - Non-deterministic choice `+` -> mCRL2: `+`
  - Quantification operator `sum x in D` -> mCRL2: `sum x: D`
  - The conditions are also translated keeping the same semantics.
  - Parentheses are added systematically to preserve precedence.
- Integration-ready with the Anemone toolchain

---

## Example of translation

Bach
```
set MyInteger = {zero, one, two, three, four}. 
    Int = {0,1,2,3,4}. 
    CBState = {closed, open, halfopen}.
    Service = {producer, cb, consumer}.

map successor: MyInteger->MyInteger. 
    toInt: MyInteger -> Int.

eqn successor(zero) = one. successor(one) = two. successor(two) = three. successor(three) = four.
    toInt(zero) = 0. toInt(one) = 1. toInt(two) = 2. toInt(three) = 3.  


proc
    ProducerAgent(reqId: MyInteger, maxReqId: MyInteger) =
        tell(request(producer, cb, reqId));
        (
            get(response(cb, producer, reqId));
            tell(success(reqId))
            +
            get(responseFailed(cb, producer, reqId));
            tell(failure(reqId))
        );
        (!(toInt(reqId)=toInt(maxReqId))) ->ProducerAgent(successor(reqId),maxReqId).



```
mCRL2
```
% mCRL2 generated from Bach !
sort
	MyInteger = struct zero | one | two | three | four;
    %Int
	CBState = struct closed | open | halfopen;
	Service = struct producer | cb | consumer;

	Elem = struct
		response(Service,Service,MyInteger) |
		request(Service,Service,MyInteger) |
		responseFailed(Service,Service,MyInteger) |
		failure(MyInteger) |
		success(MyInteger);

	BB = Bag(Elem);

map
	successor: MyInteger -> MyInteger;
	toInt: MyInteger -> Int;

eqn
	successor(zero) = one;
	successor(one) = two;
	successor(two) = three;
	successor(three) = four;
	toInt(zero) = 0;
	toInt(one) = 1;
	toInt(two) = 2;
	toInt(three) = 3;

act
	tell, get, ask, nask: Elem;
	tb, gb, ab, nab: Elem;
	Told, Got, Asked, Nasked: Elem;

proc
	Blackboard(myBB: BB) =
		sum x: Elem. tb(x) . Blackboard(myBB + {x:1}) +
		sum x: Elem. (count(x,myBB) > 0) -> gb(x) . Blackboard(myBB - {x:1}) +
		sum x: Elem. (count(x,myBB) > 0) -> ab(x) . Blackboard(myBB) +
		sum x: Elem. (count(x,myBB) == 0) -> nab(x) . Blackboard(myBB);

	ProducerAgent(reqId: MyInteger, maxReqId: MyInteger) =
		tell(request(producer,cb,reqId)) . (get(response(cb,producer,reqId)) . tell(success(reqId)) + get(responseFailed(cb,producer,reqId)) . tell(failure(reqId))) . 
		(! (toInt(reqId) == toInt(maxReqId))) ->
		 	(ProducerAgent(successor(reqId),maxReqId));


init
	allow({Told, Got, Asked, Nasked},
		comm({
			tb|tell -> Told,
			gb|get  -> Got,
			ab|ask  -> Asked,
			nab|nask -> Nasked
		},
		Blackboard({:}) 
		|| %... Entre  your agents
		)
	);
```
