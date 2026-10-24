TLSProfiles:
  tester:
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "/certs/server-ecc-cert.pem"
    PrivateKeyPath: "/certs/server-ecc-key.pem"
    TestRole: Tester
    TLSRole: Server
    CACertificateType: ecdsa
    CertificateType: ecdsa
    PrivateKeyType: ecdsa
    CertificateSignatureAlgorithm: {ecdsa,sha256}
    Version: TLS12
    CipherSuites: [TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256]
    Compressions: [null]
  target:
    TestRole: Target
    TLSRole: Client
    LibraryName: "wolfSSL"
    LibraryVersion: "5.3.0"
    LibraryPath: "/opt/wolfssl-src/examples/client/client"
    Reconnect: true
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "/certs/client-ecc-cert.pem"
    PrivateKeyPath: "/certs/client-ecc-key.pem"
    ExecutionTimeoutMillis: 120000
    CACertificateType: ecdsa
    CertificateType: ecdsa
    PrivateKeyType: ecdsa
    CertificateSignatureAlgorithm: {ecdsa,sha256}
    Version: TLS12
    CipherSuites: [TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256]
    Compressions: [null]
