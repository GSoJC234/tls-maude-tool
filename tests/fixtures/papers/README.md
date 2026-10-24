# Paper fixtures

These fixtures encode published TLS test inputs and record how far the local
tool and target can exercise each case. A message-path match alone does not
establish a full vulnerability reproduction; the results and remaining limits
are listed with each paper group.

The files follow the current tool's input roles:

- assumed.tester_scenario is an executable message-building script.
- tlsprofile.dsl describes the tester and target used by that script.
- deviation.dsl states the implementation behavior that differs from the
  formal model.

The benchmark material in codex-experiment2 uses scenario.dsl for a
ScenarioProperty. That property is a model-level trace condition, not a wire
message script, so it cannot replace assumed.tester_scenario. Its TLSProfile
and BehaviorDeviation examples were used as the style reference. Typed DSL
values are preferred; no paper fixture currently needs byte(...) or
invalidByte(...).

## Fixture-to-paper mapping

| Fixture folders | Paper table | Mapping |
|---|---|---|
| dy-fuzzer/table2-1 through table2-7 | DY-Fuzzer Table 2 | Rows 1–7 in order |
| proinspector/table1-1 through table1-4 | ProInspector Table 1 | Rows 1–4 in order |
| protocol-guard/table10-57 through table10-72 | ProtocolGuard Table V | Bug IDs 57–72; table10 is the fixture naming convention |
| tls-deepdiffer/table6-1 through table6-5 | TLS-DeepDiffer Table VI | CVEs assigned by the request; table6-2 is CVE-2014-0198 (paper row 3), and table6-3 is CVE-2014-0224 (paper row 2) |
| tls-deepdiffer/table7-1 through table7-20 | TLS-DeepDiffer Table VII | Rows 1–20 in order |
| tls-anvil/case1 through case8 | TLS-Anvil test groups | Cases grouped according to TLS-Library docker/papers/tls-anvil |

The TLS-Anvil Docker grouping is: case1 has TLS-Anvil cases 01, 02, 05, 06,
and 12–18; case2 has 03, 08, and 21–23; case3 has 04 and 11; case4 has 10;
case5 has 07; case6 has 09; case7 has 19; and case8 has 20. The Docker group
folders contain one nested fixture directory per finding, so each scenario
can be selected and run independently.

## DY-Fuzzer

| Fixture | Paper item | Review |
|---|---|---|
| table2-1 | CVE-2021-3449, SDOS1 | The scenario completes an initial TLS 1.2 handshake, then sends a client-initiated renegotiation ClientHello on the same connection. The stock wolfSSL server example does not proactively send HelloRequest. On handshake 2, the BehaviorDeviation adds signature_algorithms_cert and removes signature_algorithms while the initial ClientHello retains signature_algorithms. This models the renegotiation input, not session resumption. |
| table2-2 | CVE-2022-25638, SIG | The target is a wolfSSL server requesting client authentication. The tester sends an RSA certificate and a DSA/SHA-256 CertificateVerify, matching the client-authentication path used by this DY-Fuzzer case. This is distinct from the server-certificate path for the same CVE in other material. |
| table2-3 | CVE-2022-25640, SKIP | The tester sends Certificate and omits CertificateVerify; the target deviation models accepting the missing proof. |
| table2-4 | CVE-2022-38152, SDOS2 | The second ClientHello models resumption after the wolfSSL context is cleared. The profile and Docker image use the Table 2 version, wolfSSL 5.4.0. |
| table2-5 | CVE-2022-38153, CDOS | The TLSProfile uses wolfSSL's stock client with `Reconnect: true`, which makes one client process perform a full TLS 1.2 handshake followed by a resumed connection. The first handshake gets a 32-byte ticket; the resumed handshake echoes the offered session ID and gets a 700-byte ticket, modeling replacement of the same cache slot. Each connection also exchanges application data so the stock client completes both runs. This is the minimal two-connection cache condition and avoids relying on random session-ID bucket collisions. |
| table2-6 | CVE-2022-39173, BUF | Both resumed and retry ClientHello messages contain 13 duplicate cipher-suite entries and omit supported_groups. |
| table2-7 | CVE-2022-42905, HEAP | The profile uses wolfSSL 5.5.0. The script includes the 12 repeated key-share inputs and the other extension types stated for the case. The paper's remaining extension count is not invented where it gives no corresponding values. The callback build option remains target build metadata, not a TLSProfile protocol field. |

## ProInspector

| Fixture | Paper item | Review |
|---|---|---|
| table1-1 | CVE-2020-24613 | The server-side script sends Finished without Certificate or CertificateVerify; the client deviation moves past the missing authentication state. |
| table1-2 | CVE-2021-3336 | The Certificate list is constructed as empty and the tester sends RSA-PSS CertificateVerify. The client deviations cover empty-certificate acceptance and continuation without a peer key. |
| table1-3 | CVE-2022-25638 | The empty Certificate and DSA/SHA-256 CertificateVerify are explicit inputs; the client deviation accepts the incompatible proof scheme. |
| table1-4 | CVE-2022-25640 | The tester sends Certificate then Finished without CertificateVerify; the server deviation treats the certificate as proof completion. |

The target versions are taken from the paper's cases. table1-3 shares a CVE
number with DY-Fuzzer table2-2, but the client/server roles and tested paths
differ.

## ProtocolGuard

The 16 folders map to Table V bug IDs 57–72. The Docker images group wolfSSL
IDs 57–63 and TLSE IDs 64–72.

| IDs | Representation review |
|---|---|
| 57–58 | Intentionally empty. These wolfSSL inputs require certificate OID values or certificate-entry extension details that the current typed certificate model does not expose. |
| 59 | The scenario expresses the signature-scheme mismatch; the earlier sweep could not complete target launch/configuration. |
| 60 | The scenario sends ClientHello without supported_versions to wolfSSL 5.8.0 configured for TLS 1.2–1.3. The actual ServerHello selected TLS 1.2 and TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256; wolfSSL also emitted the TLS 1.2 downgrade sentinel. Scenario assertions for message type, version, and cipher suite passed. |
| 61 | The TLS 1.3 legacy-version input is represented and the deviation relaxes the legacy-version check. |
| 62 | The early-data/resumption flow is represented, but startup epoch and ticket-age state are absent from the formal model. |
| 63 | Duplicate supported_groups extensions are sent and the target duplicate-extension check is relaxed. |
| 64 | The tester profile selects `table10-64/malformed-oid-client-cert.pem`; the scenario sends it after the TLSE server requests client authentication. The target parses the certificate and logs `Verified: (null)`. |
| 65 | Sends a valid OCSP `status_request` CertificateEntry extension that the target ClientHello did not request. The TLSE client completes the handshake. |
| 66 | Sends an ECDSA certificate whose outer signature AlgorithmIdentifier has an invalid NULL parameter. The TLSE client completes the handshake. |
| 67 | Sends an RSA-PSS-RSAE-SHA256 CertificateVerify although the TLSE ClientHello does not offer RSA-PSS. The TLSE client completes the handshake. |
| 68 | Completes an initial handshake, then sends a PSK ClientHello with a valid generated identity and binder but no `psk_key_exchange_modes`. The TLSE server responds with ServerHello. The shipped server example does not issue NewSessionTicket, so the scenario creates a synthetic ticket from the established session. |
| 69 | Advertises only secp521r1, which the target does not support. The TLSE server sends HelloRetryRequest asking for secp256r1 instead of aborting; the scenario asserts that group. |
| 70 | ClientHello without supported_versions is sent; the TLSE server selects TLS 1.3 and the scenario asserts the ServerHello result. |
| 71 | Advertises secp384r1 but sends a secp256r1 key share. The TLSE server returns an ordinary ServerHello with a secp256r1 key share, and the scenario asserts it. |
| 72 | Completes an initial handshake, then sends a PSK ClientHello with a valid generated identity and binder and raw `psk_key_exchange_modes` value `FF`. The TLSE server responds with ServerHello. |

Focused live runs for IDs 64–72 use a new TLS-Library TLSE runner and TLSE's
shipped `tlshelloworld` / `tlsclienthello` examples. For client-side cases 65–67,
the MTA server sends the TLS 1.3 compatibility ChangeCipherSpec after
ServerHello; without it, the baseline TLSE client rejects the flight before the
finding-specific input is reached. The runner can launch the examples but they
do not expose most TLSProfile choices, so the scenario crafts the peer messages
and assertions against the examples' fixed defaults. When `--profile` is
supplied, the MTA runner uses configured tester CA, certificate, and key paths
in preference to the corresponding CLI fallback paths.

## TLS-DeepDiffer Table VI

| Fixture | Paper item | Representation review |
|---|---|---|
| table6-1 | CVE-2014-0160, Heartbleed | The ClientHello heartbeat extension is constructed with an ordinary bytes value; no byte reference is needed. The later heartbeat request/response and disclosure bounds are outside the first-message check and are not modeled as an outcome. |
| table6-2 | CVE-2014-0198, paper Table VI row 3 | The `assumed.tester_scenario` preserves the paper's malformed ClientHello extension probe. A separate API-level reproducer, `table6-2/cve-2014-0198-api-repro.c`, forces the pending-write/alert-dispatch interleaving and reproduces the crash on OpenSSL 1.0.1g. |
| table6-3 | CVE-2014-0224, paper Table VI row 2 | The scenario sends ChangeCipherSpec after the server flight and before ClientKeyExchange, exercising the vulnerable server's early-CCS path. The deviation models the weak-secret state; a full reproduction also needs a vulnerable OpenSSL client and a MITM that injects CCS in both directions and carries the following handshake records under the weak keys. |

### CVE-2014-0198 and CVE-2014-0224 patch/reproduction notes

- CVE-2014-0198 is conditional on `SSL_MODE_RELEASE_BUFFERS`; it is not enabled by default. OpenSSL commit `b107586` fixes the null pointer dereference by moving the `wb->buf == NULL` allocation check until after any pending alert has been dispatched. The pending-alert dispatch can recursively call `do_ssl3_write`; with buffer release enabled, that inner write can free the shared write buffer before the outer call continues. The API-level reproducer uses a small nonblocking BIO pair to force `SSL_write` to return `WANT_WRITE`, injects a malformed TLS record while that write is pending, then resumes the write and sends its remaining data. The nested alert write frees the buffer and the outer write crashes on OpenSSL 1.0.1g. Run it against an affected build with:

  ```sh
  docker run --rm --platform linux/amd64 --entrypoint /bin/sh \
    -v "$PWD/tests/fixtures/papers/tls-deepdiffer/table6-2/cve-2014-0198-api-repro.c:/tmp/repro.c:ro" \
    tls-deepdiffer-table6-2-101g:local -lc '
      apt-get update -qq && apt-get install -y -qq gcc >/dev/null &&
      /opt/openssl/bin/openssl req -x509 -newkey rsa:2048 -nodes -days 1 \
        -subj /CN=localhost -keyout /tmp/key.pem -out /tmp/cert.pem >/dev/null 2>&1 &&
      gcc -I/opt/openssl/include /tmp/repro.c -L/opt/openssl/lib \
        -Wl,-rpath,/opt/openssl/lib -lssl -lcrypto -o /tmp/repro &&
      /tmp/repro /tmp/cert.pem /tmp/key.pem
    '
  ```

  The affected build exits with signal 11 (shell status 139) at the second application write. The same harness against OpenSSL 1.0.1h returns `WANT_WRITE` there and remains alive. The MTA `assumed.tester_scenario` models peer messages but cannot force the server application's nonblocking write/read schedule or socket backpressure, so the original malformed-ClientHello scenario remains a protocol probe and does not itself reproduce CVE-2014-0198. The same source is also built into the TLS-Library table6-2 image as `/opt/openssl/bin/cve-2014-0198-api-repro`; build and run instructions are in `TLS-Library/docker/papers/tls-deepdiffer/table6_2/README.md`.
- CVE-2014-0224 is reproduced as an attack only between vulnerable OpenSSL client and server implementations with an active MITM. The MITM injects early CCS messages after cipher negotiation but before the master secret is established; both endpoints then latch key material derived from the empty master secret, and the attacker must continue the handshake with records protected under those keys. OpenSSL commit `bc8923b` adds an explicit `SSL3_FLAGS_CCS_OK` state check before processing CCS, and commit `006cd70` additionally rejects a zero-length master secret. The table6-3 scenario is a server-side acceptance probe, not the full MITM exploit: it observes the 1.0.1g target switching record processing after early CCS, then its plaintext ClientKeyExchange gets `BAD_RECORD_MAC` because the MTA scenario does not construct the weak-key-encrypted flight. OpenSSL 1.0.1h is the patched comparison version.
| table6-4 | CVE-2018-1000159 | The scenario now encrypts the server Finished and sends 11-byte ApplicationData, giving the TLS 1.2 AES-CBC record one padding byte. The MTA DSL cannot alter ciphertext after encryption, so the invalid-MAC acceptance is verified by the tlslite-ng helper-level reproducer under `TLS-Library/docker/papers/tls-deepdiffer/table6_4/`. |
| table6-5 | CVE-2022-46505 | The scenario sends a one-byte SessionID and a valid SignatureAlgorithms extension, then observes ServerHello and ChangeCipherSpec. A separate interrupted-handshake bootstrap is required to leave a zero-MasterSecret cache entry; the companion harness verifies the server Finished using that all-zero secret. |

### Runtime checks for Table VI (2026-10-22)

| Fixture | Runtime result |
|---|---|
| table6-1 | Reproduced against OpenSSL 1.0.1f: the client sent a Heartbeat request with a 65-byte payload and a declared payload length of 65,535; the server returned 65,535 payload bytes. |
| table6-2 | The original `assumed.tester_scenario` is not a crash reproducer: its malformed ClientHello extension length received a normal ServerHello, Certificate, and ServerHelloDone from OpenSSL 1.0.1g. The supplemental API-level harness reproduced the CVE on OpenSSL 1.0.1g (segmentation fault, exit 139) and did not crash on OpenSSL 1.0.1h. |
| table6-3 | OpenSSL 1.0.1g accepted the early CCS without an immediate alert, then returned fatal `DECRYPTION_FAILED` (`02 15`) when the probe sent a plaintext ClientKeyExchange. The same input against OpenSSL 1.0.1h returned fatal `UNEXPECTED_MESSAGE` (`02 0a`) immediately at the early CCS. This confirms the vulnerable server-side CCS acceptance and the patch's state check; it does not demonstrate the full two-endpoint MITM or successful use of the weak key. The MTA scenario's equivalent probe also reached the vulnerable path and received fatal `BAD_RECORD_MAC`. |
| table6-4 | tlslite-ng 0.7.3's `ct_check_cbc_mac_and_pad` accepted a deliberately invalid SHA-1 MAC when the TLS CBC padding was one byte. The scenario's 11-byte ApplicationData exercises that padding boundary, but the DSL cannot tamper with the ciphertext after calculating its valid MAC; see the helper-level reproduction in `TLS-Library/docker/papers/tls-deepdiffer/table6_4/`. |
| table6-5 | MatrixSSL 4.5.1 resumed a cache entry after the bootstrap peer received only ServerHello and disconnected before ClientKeyExchange. The MTA scenario then sent SessionID `00` (length 1) and received a ServerHello echoing that one-byte ID followed by ChangeCipherSpec. A separate harness decrypted and verified the server Finished MAC and verify_data with the all-zero MasterSecret, confirming the CVE's effect. |

## TLS-DeepDiffer Table VII

| Fixture rows | Input represented | Remaining model gap |
|---|---|---|
| table7-1–table7-3 | The affected TLS 1.2 flows use TLS 1.0 for the tested record. table7-1 and table7-3 test ApplicationData; table7-2 tests ClientKeyExchange (an HS3 record) and ApplicationData. | The scenario encodes the record-layer version, but the formal model does not retain or check it. |
| table7-4–table7-6 | 33-byte ClientHello SessionID | The target's response to the overlong value is represented by noCheck(11). |
| table7-7 | 31-byte ClientHello SessionID sent to wolfSSL 5.5.1 | The deviation sets the server to its error state for this tested input, representing the paper's finding that wolfSSL only responds to a 32-byte SessionID. The behavior DSL cannot yet condition this deviation on the SessionID length, so it is scoped to this single-input fixture. |
| table7-8–table7-9 | The typed buildChangeCipherSpec(..., false) call creates a CCS body value of zero. | CCS payload octets and their validation are abstracted away by the model. |
| table7-10 | 17 invalid compression-method entries | noCheck(2) relaxes the requirement to include the null method; the formal model does not represent mbedTLS's implementation-specific 16-entry limit. |
| table7-11–table7-15 | Two supported_groups extensions in one ClientHello | The input uses two typed extension-builder calls. The deviations relax duplicate-extension rejection. |
| table7-16–table7-20 | Lists exceed the paper's implementation limits: 151 cipher suites, 33 groups, 65 signature algorithms, 17 supported versions, and 33 signature algorithms. | The oversized typed lists are constructed, including 17 supported_versions values in table7-19. The model does not encode each library's implementation-specific list cap or resulting response. |

## TLS-Anvil

The 23 Table 2 findings are independent run units, nested under the eight
Docker group folders. For example, `case1/case02` is TLS-Anvil finding 02 and
`case2/case23` is finding 23. Each `caseNN` folder contains one
`assumed.tester_scenario`, `deviation.dsl`, and `tlsprofile.dsl`; each
non-empty scenario describes one connection and has a profile for that
finding's target role/version. Five findings remain intentionally empty
because the current model cannot construct their required input.

| TLS-Anvil case | Independent fixture | Representation review |
|---|---|---|
| 01 | case1/case01 | CBC-SHA256 invalid ciphertext and padding-oracle/crash behavior are not expressible by the current record model. |
| 02 | case1/case02 | Short TLS 1.3 ServerHello handshake length is sent; parser-loop outcome is not modeled. |
| 03 | case2/case03 | Empty Certificate, RSA-PSS CertificateVerify, and Finished are sent; deviations represent empty-certificate acceptance and continuation without a peer key. |
| 04 | case3/case04 | Encrypted extra CCS follows the handshake; LibreSSL's read/write-key direction error is not modeled. |
| 05 | case1/case05 | EMS transcript-length mismatch input is not expressible. |
| 06 | case1/case06 | ServerKeyExchange uses unoffered secp192r1; a matching noCheck deviation is present. |
| 07 | case5/case07 | ServerKeyExchange uses unoffered secp521r1; a matching noCheck deviation is present. |
| 08 | case2/case08 | ECDSA/SHA-224 is set in the tester server profile and sent in ServerKeyExchange to the wolfSSL client. |
| 09 | case6/case09 | Negotiated maximum-fragment-length extension/state is not modeled. |
| 10 | case4/case10 | ServerHello handshake is split at a one-byte record boundary. |
| 11 | case3/case11 | ClientHello offers 33 signature algorithms. |
| 12 | case1/case12 | HRR requests secp384r1; client retry and MatrixSSL client outcome are not modeled. |
| 13 | case1/case13 | ClientHello offers 33 supported groups. |
| 14 | case1/case14 | `c[UNKNOWN]` encodes record version `03 FF`; arbitrary minor-byte values are not available. |
| 15 | case1/case15 | ClientHello advertises a higher version while the record uses TLS 1.2; fallback outcome is not modeled. |
| 16 | case1/case16 | ClientHello is built without adding extensions; absence and an empty extension vector are not distinguished. |
| 17 | case1/case17 | RSA cipher suite is paired with an ECC supported-groups extension. |
| 18 | case1/case18 | ClientHello handshake record is split at a one-byte boundary; this fixture targets MatrixSSL server. |
| 19 | case7/case19 | Negotiated maximum-fragment-length extension/state is not modeled. |
| 20 | case8/case20 | EC point-format negotiation is not exposed by the current typed model. |
| 21 | case2/case21 | ServerHello handshake is split at a one-byte record boundary. |
| 22 | case2/case22 | ClientHello offers 151 cipher suites to the wolfSSL server. |
| 23 | case2/case23 | ClientHello offers 33 signature algorithms to the wolfSSL server. |

## Validation and local message checks (2026-10-22)

- After splitting, parsed all 23 TLS-Anvil scenarios, loaded all 23 TLS
  profiles and behavior deviations, and dynamically compiled all 18
  non-empty scenarios. Each non-empty scenario has one connection; five are
  intentionally empty due to model gaps. This checks fixture structure and
  scenario compilation, not vulnerable behavior or a Docker end-to-end run of
  the current split fixtures.
- Historical checks on the other-paper fixtures loaded all 75 profiles and all
  75 behavior deviations and dynamically compiled all 64 non-empty scenarios.
  The counts include the former 23 per-finding TLS-Anvil folders.
- The historical Docker sweep ran the 64 non-empty scenarios against their
  local TLS-Library paper target images. It used an internal Docker network
  with no published host ports; temporary copies stopped after the first
  tool-originated send.
- 45 first sends reached the target and produced a MESSAGE_SENT event; 8
  scenarios stopped before a send; 11 target launch/readiness attempts failed.
  This verifies the former fixtures' first-message path, not complete traces or
  the current per-finding directories.

The Docker sweep totals below are historical, from the former 23 separate
TLS-Anvil fixture directories and before the wolfSSL 5.8.0 version-range runner
fix. A focused rerun of table10-60 after that fix reached the target and
received the TLS 1.2 ServerHello described above. Those per-fixture first-send
results do not validate the current grouped TLS-Anvil scenarios.

| Group | First send reached target | No tool MESSAGE_SENT | Target launch/readiness failed |
|---|---:|---:|---:|
| DY-Fuzzer | 7/7 | 0 | 0 |
| ProInspector | 3/4 | table1-2 | 0 |
| ProtocolGuard | 0/10 (historical) | table10-59, table10-67 | table10-60–63, table10-68–71 |
| TLS-DeepDiffer | 21/25 | table6-4 | table7-2–table7-4 |
| TLS-Anvil (former per-finding fixtures) | 14/18 | case1/case02, case1/case06, case1/case12, case2/case03 | 0 |

The ProtocolGuard row above records the old first-send sweep, when TLSE had no
runner adapter. The focused TLSE rerun above supersedes it for IDs 64–72.
Remaining historical launch issues are specific: the ProInspector table1-2
wolfSSL target client exits before the first send; TLS-DeepDiffer table6-4 and
table7-2/table7-4 use tlslite-ng targets that do not become ready, while
table7-3's BoringSSL target does not become ready; three TLS-Anvil target
processes exit before the first send and case03's wolfSSL target exits without
sending. These are launch/runner outcomes, not findings about target
vulnerability behavior.

## Second review

After updating the fixtures and rerunning the checks, the previous review
issues are resolved as follows:

- Table-to-folder mappings now match the papers and the requested case names,
  including the non-sequential TLS-DeepDiffer Table VI mapping.
- The DY-Fuzzer client-authentication role, wolfSSL versions, and session-cache
  setup are corrected. TLS-Anvil's 23 paper findings are mapped into eight
  Docker groups, with one independent nested fixture and trace or limitation
  note per finding.
- The typed invalid-compression mapping and ECDSA/SHA-224 profile value are
  supported; TLS-DeepDiffer table7-19 compiles and sends its first message.
- The prior README statements about missing profile paths, aliases, stale
  Docker COPY paths, a 32-connection ticket prefill, and TLS-Anvil being out of
  scope have been removed or corrected.
- Every non-empty deviation was checked against its tester scenario and
  profile. Remaining blank scenarios and unsupported model behaviors are
  explicitly identified above and in SUGGEST.md.

See SUGGEST.md for the model and runner improvements that remain useful beyond
these fixtures.
