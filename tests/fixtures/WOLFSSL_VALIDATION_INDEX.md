# wolfSSL CVE empirical-validation index

These are hand-written, assumed tester scenarios while `tls-maude-model` is
being revised. They are not claimed to be generated formal traces. The model
repository was not changed. A `verified` result requires the same malicious
scenario and defect-triggering field to produce the CVE-specific
vulnerable/fixed difference, plus a normal or same-path defect-suppressing
sister control. Fresh TLS nonces and keys mean that entire network transcripts
are generally not byte-for-byte identical. `Partial` means a narrower
implementation effect was observed, but the CVE-specific impact in the
validation contract was not established. See each linked fixture for exact
builds, inputs, and logs. None of these results alone proves a transparent
MITM exploit.

| CVE | Status | Observed result / remaining oracle |
| --- | --- | --- |
| [2026-55962](cve-2026-55962/) | Partial | Finished-only post-handshake authentication is parsed by 5.9.1 but not 5.9.2; authenticated application state was not shown. |
| [2026-6412](cve-2026-6412/) | Verified | MD5-signed received certificate accepted by 5.9.1, rejected by 5.9.2. |
| [2026-3549](cve-2026-3549/) | Verified | Received ECH ClientHello overflows 5.8.4 ASan; 5.9.0 rejects safely, and the non-underflowing same-parser control is safe on both. |
| [2026-3849](cve-2026-3849/) | Verified | Received ECH retry config survives normal Get/Set flow; 5.8.4 overflows during second ClientHello, 5.9.0 rejects safely, and both pass the small-config control. |
| [2026-2645](cve-2026-2645/) | Partial | CertificateVerify before ClientKeyExchange reaches a later parser stage in 5.8.2; both versions reject the handshake. |
| [2026-3230](cve-2026-3230/) | Verified | Missing key_share after HRR completes handshake/data on 5.8.4 with the build's modeled zero secret; 5.9.0 rejects. |
| [2025-11936](cve-2025-11936/) | Partial | Duplicate KeyShareEntry changes parser behavior, but the claimed leak was not observed. |
| [2025-11935](cve-2025-11935/) | Verified | Resumption PSK-DHE without ServerHello key_share completes on 5.8.2; 5.8.4 rejects. |
| [2025-11934](cve-2025-11934/) | Verified | Unoffered but valid CertificateVerify signature scheme accepted by 5.8.2; 5.8.4 rejects. |
| [2025-11933](cve-2025-11933/) | Verified | Duplicate CKS extensions leak on 5.8.2 ASan/LSan; 5.8.4 rejects without leak. |
| [2025-12889](cve-2025-12889/) | Verified | TLS 1.2 CertificateVerify uses a scheme absent from CertificateRequest; 5.8.2 accepts, 5.8.4 rejects. |
| [2024-5814](cve-2024-5814/) | Verified | TLS 1.2 downgrade selects an unoffered cipher suite; 5.7.0 completes, 5.7.2 rejects. |
| [2024-0901](cve-2024-0901/) | Verified | Valid-tag TLS 1.3 record with empty inner plaintext overflows on 5.6.6 ASan; 5.7.0 rejects safely. |
| [2023-6936](cve-2023-6936/) | Verified | Fragmented ClientHello causes callback-log OOB read on 5.6.4 ASan; 5.6.6 does not. |
| [2023-3724](cve-2023-3724/) | Verified | Key-share-less ServerHello after HRR completes handshake/data on 5.6.0; 5.6.2 fails. |
| [2023-6937](cve-2023-6937/) | Partial | Coalesced plaintext messages cross the handshake key boundary on 5.6.4, but application-data exchange fails. |
| [2022-39173](cve-2022-39173/) | Verified | HRR after ticket resumption and 13 duplicate cipher suites overflows 5.4.0 ASan; 5.5.1 is safe. |
| [2022-38153](cve-2022-38153/) | Verified | 31 short tickets then one large received ticket invalid-frees on 5.3.0; 5.5.0 completes. |
| [2022-38152](cve-2022-38152/) | Verified | `wolfSSL_clear()` followed by a resumed ClientHello crashes 5.4.0; 5.5.0 and a free/new control succeed. |
| [2021-44718](cve-2021-44718/) | Partial | Wrong-side ClientHello accepted by 5.0.0 but no persistent loop observed; 5.1.0 rejects. |

For parser-only or memory-safety cases, `verified` does not mean a complete TLS
handshake. The fixture-specific README states the exact oracle. A sister
control may have been run on only one version; consult the case-specific
matrix before inferring a complete 2x2 experiment. The status in this index
is a snapshot of 15 verified and 5 partial cases.
