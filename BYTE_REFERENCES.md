# Opaque byte values in user DSLs

Any **value** term in `TLSProfile` or `BehaviorDeviationSpecification` can contain
`byte("00ff")` or `invalidByte("00ff")`, including nested list, call, brace, and
dotted terms. The argument is a quoted, even-length hexadecimal sequence without
`0x`; `byte("")` is an empty sequence. Leading zeroes are preserved. The
`invalidByte` spelling is the user's assumption; the tool does not decide whether
the bytes violate an RFC or an implementation check.

During generation the tool assigns occurrence-local IDs in deterministic source
and expanded-behavior order. Both DSLs use the same rule:

```text
byte("00ff")        -> byteRef(B0)
invalidByte("0001") -> invalidByteRef(B1)
```

The generated Maude module declares the `Bn` constants with sort `ByteRefId`.
The formal model must later provide that sort and the `byteRef` and
`invalidByteRef` constructors with the needed field-specific overloads. The
current model is not changed by this implementation and cannot be assumed to
execute byte-reference modules yet. `maude("...")` is an opaque escape; byte
constructors embedded in its text are rejected rather than silently copied.

When the formal model is unavailable, an assumed scen can use the same references.
At execution, supply the original DSL inputs directly:

```text
--run scenario_0.tester_scenario ... \
  --profile tlsprofile.dsl --byte-deviation deviation.dsl
```

`--profile` also supplies the byte-reference profile. Alternatively, pass a
separate `--byte-profile` path. If behavior expansion uses a value-domain DSL,
also pass `--byte-value-domain`. Before network activity, `--run` reconstructs
the occurrence-order mapping from those files and checks that every scen ID
exists and uses the matching `byteRef` or `invalidByteRef` constructor. No
sidecar or file hash is created or checked. If a DSL changes, an unchanged ID
can map to different bytes; use the intended DSL revision for each run.

References resolve to `byte[]` at the scen execution boundary. Scen builder
signatures remain `Variable` and pass `getValue()` directly to TLS-Attacker's
`List<?>` setters. The action interprets semantic constants and raw bytes when
it executes. Declared length fields accept a byte reference only when it contains
the exact encoded width of that field and remain independent of payload size.
For a mixed wire list such as `c[secp256r1 byteRef(B0)]`, the tool retains the
ordered, live list of enum members and byte arrays without pre-encoding it;
the TLS-Attacker action encodes each element in order. A `SessionTicket`, `PskSet`, public
key, or other workflow handle is semantic state rather than a directly encoded
field; use the existing typed scen value in those positions. The older
`bytes(...)` scen function remains available.

For RSA ClientKeyExchange, the four-argument builder keeps its existing behavior.
A fifth argument supplies exact encrypted-premaster-secret bytes on the wire;
the local 48-byte premaster secret is still the fourth argument. For RSA-PSK,
the six-argument positional form instead takes the External PSK key and the
wire PSK identity after the four existing arguments:

```text
buildClientKeyExchange(N1 . CI, c[client-key-exchange], v[1], v[2], invalidByteRef(B0))
buildClientKeyExchange(N1 . CI, c[client-key-exchange], v[1], v[2], byteRef(B0), invalidByteRef(B1))
```

In the second line, `B0` can come from `ExternalPSKKey: byte("...")` in
TLSProfile and `B1` from a BehaviorDeviation
`setM(pskIdentity, invalidByte("..."))`.
The RSA ciphertext is generated normally; `B0` contributes to the RSA-PSK
premaster secret and `B1` is serialized as the PSK identity. The existing
six-argument `(field, value)` form also remains accepted. These positional
forms are scen execution contracts; the current formal model does not yet
generate them. At present, `ExternalPSKKey` is a profile byte-reference source,
not an instruction to configure the target TLS library; the peer must use the
matching PSK through its own configuration.

TLSProfile control metadata such as `TLSRole`, `TestRole`, endpoint ports, and
boolean flags still needs a concrete value to choose execution/model branches.
The byte-reference mechanism is intended for message value fields, not
execution metadata. Runtime-only profile fields are marked by source-location
comments in generated modules.
