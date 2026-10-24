// TLS-Anvil Table 2 case17. RSA cipher suite와 ECC supported_groups 확장을 함께 보냄. MatrixSSL 처리 결과는 모델링하지 않음.
BehaviorDeviationSpecification:
  // TLS-Anvil builds its ClientHello from all implemented ECDH suites plus the selected non-ECDH suite; this fixture represents the 37 typed ECDH suites plus TLS_RSA_WITH_AES_128_CBC_SHA.
  // supported_groups carries the original opaque two-byte value (123, 124), since it is not a recognized NamedGroup.
  // TLS-Anvil's default ClientHello also includes EC point formats, renegotiation_info, and signature_algorithms. The tool represents these with typed constructors; SM2_SM3 is omitted because the current DSL has no constant for it.
  // MatrixSSL 4.3.0 with its default ECC and RSA suites enabled replies with fatal handshake_failure for group 0x7B7C. With secp256r1 in the same input, it sends ServerHello and selects an ECDHE_RSA suite.
  // Disabling the ECDHE suites with MatrixSSL's -x option makes this input fall back to the selected RSA suite, masking the Table 2 behavior; that is not the TLS-Anvil target configuration.
