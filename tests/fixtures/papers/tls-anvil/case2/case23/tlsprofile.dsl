// Per-finding endpoint profile for TLS-Anvil Table 2 case23; this directory is an independent run unit.
TLSProfiles:
  tester:
    TestRole: Tester
    TLSRole: Client
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "/certs/client-rsa-cert.pem"
    PrivateKeyPath: "/certs/client-rsa-key.pem"
    CACertificateType: rsa
    CertificateType: rsa
    PrivateKeyType: rsa
    CertificateSignatureAlgorithm: {rsa,sha256}
    Version: TLS12
    CipherSuites: [TLS_ECDHE_RSA_WITH_AES_128_GCM_SHA256]
    Compressions: [null]
    SignatureAlgorithms: [
      rsa_sha256, rsa_sha256, rsa_sha256, rsa_sha256, rsa_sha256, rsa_sha256, rsa_sha256, rsa_sha256,
      rsa_sha256, rsa_sha256, rsa_sha256, rsa_sha256, rsa_sha256, rsa_sha256, rsa_sha256, rsa_sha256,
      rsa_sha256, rsa_sha256, rsa_sha256, rsa_sha256, rsa_sha256, rsa_sha256, rsa_sha256, rsa_sha256,
      rsa_sha256, rsa_sha256, rsa_sha256, rsa_sha256, rsa_sha256, rsa_sha256, rsa_sha256, rsa_sha256,
      rsa_sha256, rsa_sha256, rsa_sha256, rsa_sha256, rsa_sha256, rsa_sha256, rsa_sha256, rsa_sha256,
      rsa_sha256, rsa_sha256, rsa_sha256, rsa_sha256, rsa_sha256, rsa_sha256, rsa_sha256, rsa_sha256,
      rsa_sha256, rsa_sha256, rsa_sha256, rsa_sha256, rsa_sha256, rsa_sha256, rsa_sha256, rsa_sha256,
      rsa_sha256, rsa_sha256
    ]
  target:
    TestRole: Target
    TLSRole: Server
    LibraryName: "wolfSSL"
    LibraryVersion: "4.5.0"
    LibraryPath: "/opt/wolfssl-src/examples/server/server"
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "/certs/server-rsa-cert.pem"
    PrivateKeyPath: "/certs/server-rsa-key.pem"
    CACertificateType: rsa
    CertificateType: rsa
    PrivateKeyType: rsa
    CertificateSignatureAlgorithm: {rsa,sha256}
    Version: TLS12
    CipherSuites: [TLS_ECDHE_RSA_WITH_AES_128_GCM_SHA256]
    Compressions: [null]
