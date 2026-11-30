# First follow-up DSL pilot

`--extend-followup request.json output-dir` is a separate feature from the
legacy `--derive-exploitability` command. In the Docker tool image, invoke it
as `run-test.sh extend-followup request.json output-dir`. The command does not
run Maude or a TLS target. It reads one concrete initial Test Case and a
versioned, researcher-authored D5 mapping registry, then emits cumulative DSL
branches for a new Maude search from the initial state.

The request JSON has `schema_version: 1`, `input_dir`, `run_id`, `case_id`,
`profile_binding_id`, `acceptance_evidence_id`, `accepted_field`,
`mapping_registry`, `mapping_id`, `max_additional_deviations` (1 through 5),
and `extra_templates: []`. Paths in a Docker request must be container-visible.
The request contains IDs and paths, not free-form DSL or RFC conclusions.

The registry has `schema_version: 1` and a `mappings` array. Each selected
mapping has `id`, `accepted_field`, a `key` identifying concrete TLS version,
message type, mutation operation/value, target role, and receive rule, plus
one or more `branches`. Each branch has an `id` and an `acceptance` object with
`behavior_id`, `phase: after_first_deviation`, `conditions`, and
`modifications`. Multiple `noCheck` and `setF` modifications may be written in
one acceptance block and count as one additional deviation.
When a target acceptance needs a separately reviewed model continuation, the
branch may also contain ordered `continuations` with `behavior_id`,
`phase: after_target_acceptance`, `conditions`, and `modifications`.
Each continuation counts as one additional deviation. The generated scenario
requires the initial deviation, target acceptance, and each continuation in
file order before `handshakeDone`; the manifest records their ordered IDs.

The first mutation is checked against the selected registry key. This pilot
supports `setM(field, value)`, `add(field, value)`, and `remove(field)` as
single first-deviation modifications. The `mutation_operation` key uses the
same operation name. For `setM` and `add`, `mutation_value` must match the
parsed DSL term, including a structured extension value such as
`keyShare(secp256r1, client, 6804)`. For `remove`, the mapping identifies only
the field and omits `mutation_value`. This covers the P3 field replacement,
P1 added extension, and P2 removed extension without changing the Maude model
or inferring a D5 mapping automatically.

For each mapping alternative, the command creates `branch-<id>/` with copied
`tlsprofile.dsl` and value-domain DSL, cumulative `deviation.dsl`, a
`scenario.dsl` whose executable goal is `handshakeDone`, and a
`branch-manifest.json`. The scenario requires the first deviation and the
acceptance behavior in order; it does not place `targetError` and
`handshakeDone` in the same path. A root `followup-manifest.json` lists all
branches. Source and output DSL hashes are stored by basename. No host path
enters a branch identifier.

This implementation supports one original behavior, one D5 acceptance block,
and ordered registry continuations within the configured limit of five added
BehaviorId blocks. A nonempty request `extra_templates` list or an already
cumulative input is rejected explicitly. Registry status and RFC rationale
are research metadata, not runtime verdicts. The artifact script invokes
this command, runs the generated Test Case, and classifies observed results.

## Reviewed amendment of an initial occurrence

The more general `--compose-followup request.json output-dir` command accepts
multiple original BehaviorIds and ordered inserted blocks. A branch may also
contain an `original_amendments` array when the reviewed first deviation must
be restricted to one observed rule occurrence and its model state updated on
that rule's RHS. Each entry has `behavior_id`, `expected_conditions`,
`expected_modifications`, `replacement_conditions`, `append_modifications`,
and `reviewed_parent_occurrence_action_index`. The expected values must match
the canonical rendering of the original block. The composer preserves every
original modification, appends the new ones in order, and rejects duplicate
or unknown original BehaviorIds. It records both condition versions, all
modifications, the reviewed parent action index, and the parent DSL hashes in
the branch manifest. Each new `ordered_blocks` entry declares `accounting` as
`tester_deviation` for a tester-sent P1--P5 operation or
`target_model_alignment` for target-side `noCheck`/`setF`. The branch's
`additional_deviation_count` counts only tester-sent blocks and is bounded by
`max_additional_deviations` (0--5). `target_model_alignment_count` and
`additional_behavior_block_count` record target-side blocks and all new blocks,
respectively; `amended_original_behavior_count` reports amendments separately.
The composer only checks DSL structure and provenance, not whether the
reported first failure or the resulting TLS effect is scientifically valid.
