// TLS-Anvil Table 2 case08 intends an unoffered ECDSA/SHA-224 ServerKeyExchange. The current MTA builder emits ECDSA/SHA-256 despite the profile setting, so the target receives an offered scheme and the finding is not reproduced.
BehaviorDeviationSpecification:
  // No additional behavior deviation is encoded for this finding.
