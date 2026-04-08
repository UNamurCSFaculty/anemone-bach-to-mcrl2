# anemone-bach-to-mcrl2

Automated translation framework from **Bach** to **mCRL2**.

This repository accompanies the paper:

> **Modelling Shared-Space Coordination in mCRL2: A Bach-to-mCRL2 Translation Framework**  
> anonymized authors 
> anonymized university 
> anonymized emails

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

## Numeric Domains and Translation of `Int` / `Nat`

A specific issue arises when translating **numeric domains** from Bach to mCRL2.

In Bach, domains may explicitly contain numeric literals, for example:
```
set Int = {0,1,2,3,4}.
```

This declaration defines a **finite domain of integers** that can be used as
parameters in processes or tuples.

However, in mCRL2, **constructors of algebraic data types cannot be numeric literals**.
Constructors must be identifiers starting with alphabetic characters.

For this reason, the translator applies the following strategy.

### Named constructors for finite numeric domains

Finite numeric domains are encoded using **named constructors**.
Bach:
```
set Int = {0,1,2,3,4}.
```

Translation in mCRL2:

```
sort
MyInteger = struct zero | one | two | three | four;
```

This encoding preserves the **cardinality and finiteness** of the original domain.

Each constructor represents one element of the original Bach set.

This ensures that the **state space remains finite**, which is required for
explicit-state model checking.

### Conversion to built-in integers

When arithmetic comparisons are required, constructors are converted to the built-in `Int` sort:
```
map
toInt: MyInteger -> Int;
```
with equations:
```
eqn
toInt(zero) = 0;
toInt(one) = 1;
toInt(two) = 2;
toInt(three) = 3;
toInt(four) = 4;
```

Arithmetic operations can then be written as:
```
toInt(reqId) == toInt(maxReqId)
```

This allows the translated model to reuse the **built-in arithmetic operators**
of mCRL2.


## Semantic interpretation

The function `toInt` defines a **semantic correspondence** between:

- the **symbolic domain** used in the translated model
- the **numeric domain** used in the original Bach program

Formally, `toInt` establishes a mapping:
```
MyInteger → Int
```
that preserves the interpretation of numeric constants.

This mapping is **total and deterministic**, ensuring that comparisons performed
in the translated model correspond exactly to those in the original Bach program.

## Rationale

This design choice has several advantages:

- it preserves the **finite nature of the Bach domain**
- it ensures **compatibility with mCRL2 typing constraints**
- it enables **arithmetic comparisons when required**
- it keeps the **state space finite**, which is necessary for model checking

As a result, both the **structure of the domain** and the **numeric interpretation**
of its elements are preserved in the translation.


## Case Studies

Three coordination mechanisms have been translated from Bach to mCRL2 as case studies:

- **Load Balancer** — distributes incoming requests across multiple workers
- **Circuit Breaker** — protects services from cascading failures by tracking error states
- **Message Broker** — mediates asynchronous communication between producers and consumers

The load balancer is the primary case study presented in the accompanying paper. The circuit breaker and message broker were developed exploratorily and serve as additional illustrations of the framework's applicability to realistic coordination patterns.

---

## Automated Proof System

The tool includes an automated proof pipeline that translates Bach temporal properties into verifiable mCRL2 artifacts, closing the end-to-end loop from Bach specification to model-checked proof.

### Bach temporal property → mCRL2

Given a Bach temporal property (e.g. `Reach #a=1`, `Next #b=2`, `(#a=1) Until (#b>=2)`), the tool automatically generates all the artifacts required for verification in mCRL2:

1. **Observable action** — a `BB_`-prefixed action added to the `act` block
2. **Blackboard guard** — a new branch in the `proc Blackboard` process, emitting the observable action whenever the content predicate holds
3. **`allow` update** — the new action is added to the `allow` set
4. **μ-calculus formula** — the temporal operator is translated into its μ-calculus equivalent following the mappings below

The three Bach operators translate as follows:

| Bach          | μ-calculus                               |
|---------------|------------------------------------------|
| `Reach φ`     | `<true*> BB_φ`                           |
| `Next φ`      | `<true> BB_φ`                            |
| `φ1 Until φ2` | `mu X. (BB_φ2 \|\| (BB_φ1 && <true> X))` |

Composed predicates (e.g. `#a=1 & #b=2`) generate a single combined guard and a single `BB_` action.

### Counterexample interpretation

When mCRL2 returns a counterexample (a trace of actions), the tool interprets it back in Bach terms: each action in the trace is mapped to the corresponding Bach operation (`tell`, `get`, `ask`, `nask`) and tuple, so the user can read the counterexample directly in the vocabulary of their original Bach program rather than in raw mCRL2 action names.

---

## Troubleshooting

### Type inference failure in `Elem` — `UnknownType` constructors

Unlike Bach, mCRL2 requires all elements stored in the blackboard to be explicitly typed. The translator therefore runs an **automatic type inference algorithm** that associates a mCRL2 sort to each field of every tuple that may appear on the blackboard.

This inference can fail in certain cases, producing constructors with `UnknownType` arguments in the generated `Elem` sort, for example:

```
Elem = struct
    ...
    reponse(UnknownType, UnknownType, MyInteger) |
    ...
```

**Cause:** This typically happens when **two sorts share elements with the same name or an overlapping structure**, making it impossible for the algorithm to unambiguously resolve the type of a given field.

**Fix:** Before running the generated mCRL2 code, inspect the `Elem` sort and verify that all constructors have been correctly typed. If any `UnknownType` appears, review your Bach sort definitions for ambiguities — in particular, check whether two sorts define elements with the same name or a common structure, and disambiguate them.

### Function call inlined as a type in `Elem` constructor

The type inference algorithm may produce an `Elem` constructor where a field type is a **function application** rather than a sort name, for example:

```
Elem = struct
    ...
    Queue(Payload, Service, Service, MyInteger, predecessor(MyInteger)) |
    Queue(Payload, Service, Service, MyInteger, MyInteger) |
    ...
```

**Cause:** This happens when a tuple is put on the blackboard with a **mapped value as argument** (e.g. `tell(Queue(..., predecessor(counter)))`). The algorithm infers the type of the field from `predecessor(counter)` and resolves it as `predecessor(MyInteger)` — the function application — instead of its return type `MyInteger`. This results in two conflicting constructors for the same tuple shape, which is invalid mCRL2.

**Fix:** Replace `predecessor(MyInteger)` (or any similar expression) with the correct return sort `MyInteger` directly in the `Elem` definition. Each tuple shape should appear only once, with plain sort names as field types.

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
		|| %... Enter  your agents
		)
	);
```
