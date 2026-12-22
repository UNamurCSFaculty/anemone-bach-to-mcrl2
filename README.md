# anemone-bach-to-mcrl2

Automated translation framework from **Bach** to **mCRL2**.

This repository accompanies the paper:

> **Modelling Shared-Space Coordination in mCRL2: A Bach-to-mCRL2 Translation Framework**  
> Corentin Reuther, Jean-Marie Jacquet 
> Nadi Research Institute, Faculty of Computer Science, University of Namur
> {corentin.reuther,jean-marie.jacquet}@unamur.be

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

## Numeric Domains — Convention

mCRL2 does not accept numeric literals as sort constructors. The **recommended convention** is therefore to declare numeric domains directly using named constructors in your Bach program:

```
set MyInteger = {zero, one, two, three, four}.
```

The translator will then generate the corresponding mCRL2 sort without any renaming:

```
sort
  MyInteger = struct zero | one | two | three | four;
```

This keeps the generated code readable and avoids implicit renaming surprises.

> **Note:** `Int` is a predefined sort in mCRL2. When you declare `set Int = {0,1,2,3,4}` in Bach, the translator recognises it as a special case and comments it out (`%Int`) in the generated mCRL2 code rather than translating it — since the sort already exists in mCRL2. Declaring it in Bach is still useful to make the domain explicit on the Bach side.

### Adding arithmetic comparisons

Named constructors are symbolic — they cannot be compared with `<`, `>` or used in arithmetic directly. When you need arithmetic comparisons, **add an explicit `Int` sort and a `toInt` map** alongside your named domain:

```
set MyInteger = {zero, one, two, three, four}.
    Int        = {0, 1, 2, 3, 4}.

map toInt: MyInteger -> Int.

eqn toInt(zero)  = 0.
    toInt(one)   = 1.
    toInt(two)   = 2.
    toInt(three) = 3.
    toInt(four)  = 4.
```

You can then use `toInt` in conditions:

```
!(toInt(reqId) = toInt(maxReqId))
```

The `Int` sort is commented out in the generated mCRL2 (`%Int`) because mCRL2 has a built-in `Int` type. The `toInt` map and its equations are translated normally and allow the model to reuse mCRL2's built-in arithmetic operators.

### Why named constructors?

- mCRL2 requires all sort constructors to be valid identifiers (alphabetic)
- Named constructors keep the state space **finite**, which is required for explicit-state model checking
- `toInt` establishes a total, deterministic mapping to the built-in `Int` sort, preserving the numeric interpretation when arithmetic is needed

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
| `Reach φ`     | `<true*> <BB_φ>true`                           |
| `Next φ`      | `<true> <BB_φ>true`                            |
| `φ1 Until φ2` | `mu X. (<BB_φ2>true \|\| (<BB_φ1>true && <true> X))` |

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

### Condition `ask(t)` / `nask(t)` translated as `()`

A conditional agent whose condition is a blackboard primitive, such as `ask(t)` or `nask(t)`, is translated with an empty condition, for example:

```
() ->
    (tell(y))
<>
    (tell(z))
```

**Cause:** mCRL2 is strict about conditions: the condition of `c -> p <> q` must be a boolean expression over data. Anemone can check the presence of a tuple on the blackboard directly in a condition, but in the mCRL2 translation the blackboard is a separate process (`Blackboard`) that agents interact with only through actions. A primitive used as a condition therefore cannot be turned into a boolean expression, and the translator leaves the condition empty, which mCRL2 rejects.

**Fix:** Express the test with the `ask` and `nask` primitives themselves rather than as a condition. For example, replace

```
ask(t) -> tell(y) <> tell(z)
```

with the choice

```
(ask(t) ; tell(y)) + (nask(t) ; tell(z))
```

which the translator turns into `(ask(t) . tell(y) + nask(t) . tell(z))`. The `ask` and `nask` actions then synchronise with the `ab` and `nab` actions of the `Blackboard` process.

**Warning : the semantics change.** In the original conditional, the test and the chosen branch are one step: evaluating the condition is not a separate action. In the rewritten choice, the test becomes an action of its own (`Asked` or `Nasked`) followed by the branch, so what was one action is now two. This can be a problem:

- other agents may act between the test and the branch, so `t` may have been removed (or added) by the time `tell(y)` or `tell(z)` runs;
- traces and counterexamples contain extra `Asked` / `Nasked` actions;
- properties that depend on the exact sequence of actions (for example with `[a]`, `<a>` or counting steps) may give different results than on the original program.


### Parameter named after a predefined mCRL2 function (`head`, `tail`)

The generated code is rejected by mCRL2 although the Bach program runs correctly in Anemone, with an error pointing to a procedure whose parameter is called, for example, `head` or `tail`.

**Cause:** mCRL2 predefines functions on its built-in data types, such as `head`, `tail`, `rhead`, `rtail` on lists, `count` on bags, or `min`, `max`, `succ`, `pred`, `abs`, `div`, `mod` on numbers. The translator copies Bach parameter names as they are, so a parameter with one of these names clashes with the predefined function.

**Fix:** Rename the parameter in the Bach program (for example `head` → `hd`, `tail` → `tl`) and translate again.

---

## Tool Interface

### Bach → mCRL2 Translator

![Bach to mCRL2 translator window](img/BachToMcrl2.png)

### Proof Translation

![Proof translation window](img/proofTranslation.png)



