# Initial test generation

`--generate-batch` expands each `valuedomain.dsl` binding and invokes Maude once
per binding. It keeps the existing `--generate-user` behavior unchanged. The
default `--max-results` is 3 per invocation.

For the fixed initial P1–P5 cohort, use
`tests/fixtures/initial/p1-p5/deviation.dsl` and `scenario.dsl` with
`--one-deviation true`. This mode selects exactly one P1–P5 BehaviorId for
each Maude call, so the five patterns are a union of bindings rather than a
Cartesian product. The normal TLS profile and concrete values remain inputs.
The concrete deviation for each call is restricted to the profile's tester
sender role; the common source DSL still covers either endpoint. P5 currently
admits `tls-12-finished`, `tls-13-finished`, and
`tls-12-certificate-request`. The Finished kinds have been checked through
Java compilation and encrypted wire output; TLS 1.2 CertificateRequest has
been checked through Java compilation and wire output. Other P5 types fail before Maude
or Java generation until their runtime projection and side effects are checked.
The example `valuedomain-tls12.dsl` and `valuedomain-tls13.dsl` are exploratory
seeds; the experiment uses profile-specific domains and records which
bindings were attempted.

```sh
java -cp 'tls-maude-tool.jar:jar/*:build/mta-dsl-overlay/tls-attacker-lib/*' \
  mta.main.Main --generate-batch \
  <tlsprofile.dsl> \
  tests/fixtures/initial/p1-p5/deviation.dsl \
  tests/fixtures/initial/p1-p5/scenario.dsl \
  <output-directory> \
  --value-domain <valuedomain.dsl> \
  --one-deviation true --max-results 3 --maude-timeout-seconds 120
```

An inapplicable pattern can be explicitly omitted from one profile's domain:

```text
Instances:
  removeNecessaryExtension: []
```

The manifest retains `pattern_bindings.P2: 0` for that profile. A missing
`Instances` declaration uses the typed value-domain cross product, so use
`[]` when the omission is intentional. The manifest records each invocation's
`pattern`, `behavior_id`, concrete binding, and status.

For a finite search pilot, add `--max-normal-steps-per-star B`. This bounds
each normal-progress `anyStep*` segment to `B` steps while retaining the
per-call `--max-results 3` cap. The manifest records `search_scope: bounded`
and `max_normal_steps_per_star: B`; invocation statuses become
`generated_within_bound` or `no_solution_within_bound`. The latter means only
that this finite search found no scenario, not that the unbounded model has no
solution. Omit the option for the original unbounded search.

In `--one-deviation true` mode, a pattern can use a different finite bound:
`--max-normal-steps-per-star 16 --pattern-step-bound P5=14`. The default 16
applies to P1–P4, and P5 uses 14. The option requires the global finite bound;
it cannot be used in Cartesian mode. Every concrete binding still starts one
Maude process and requests at most three raw results. The batch manifest records
the override in `pattern_step_bounds` and the effective
`max_normal_steps_per_star` on each invocation, including no-solution and
timeout entries. A smaller P5 bound changes coverage and does not prove
unbounded completeness.

```sh
java -cp 'tls-maude-tool.jar:jar/*:build/mta-dsl-overlay/tls-attacker-lib/*' \
  mta.main.Main --generate-batch \
  tests/fixtures/papers/proinspector/table1-1/tlsprofile.dsl \
  tests/fixtures/papers/proinspector/table1-1/deviation.dsl \
  tests/fixtures/papers/proinspector/table1-1/scenario.dsl \
  work/initial-table1-1 --maude maude --max-results 3
```

Use `--value-domain <path>` for parameterized deviations. Nested `oneOf(...)`
inside `Instances` is resolved before generation. Each invocation directory
contains a concrete `deviation.dsl`, Maude module and log, generated `Scen`
files, and compiled Java source. `batch-manifest.json` records bindings, raw
Maude results, distinct `Scen` counts, unique Java tests, and duplicate test
provenance. A binding with no `Scen` is `no_solution` and does not add a Java
test; a generation or compilation failure is `generation_error` and makes the
command fail after the manifest is written.
Each invocation has a bounded Maude runtime (120 seconds by default). If it
expires, the invocation is `timeout`, distinct from `no_solution`; the command
fails after recording the result. The batch manifest is atomically updated
after each invocation, so an interrupted experiment retains completed work.

Before fixing the experiment test set, check the target profile with
TLS-Library's `--check-profile` command and pass its JSON output with
`--eligibility-result <path>`. An `unsupported` result excludes the profile
from generation and from the test count. The profile SHA-256 in the check
result must match the current DSL file. Without that file the manifest says
`not_checked`, and its count is a generation pilot rather than an eligible
experiment denominator.

The generated Java source is preserved for inspection and compilation. The
runtime `--run` command still consumes the generated `.tester_scenario`; pass
the invocation's concrete `deviation.dsl` as `--byte-deviation` when byte
references occur.
