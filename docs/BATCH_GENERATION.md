# Initial test generation

`--generate-batch` expands each `valuedomain.dsl` binding and invokes Maude once
per binding. It keeps the existing `--generate-user` behavior unchanged. The
default `--max-results` is 3 per invocation.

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
