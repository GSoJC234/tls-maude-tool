// TLS-Anvil Table 2 case20. TLS 1.2 ClientHello offers secp256r1 and omits ec_point_formats; Rustls 0.19 returns fatal HANDSHAKE_FAILURE instead of ServerKeyExchange.
BehaviorDeviationSpecification:
  // No model-side behavior override is needed to observe this library response.
