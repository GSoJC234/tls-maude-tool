TLSProfiles:
  tester:
    TestRole: Tester
    TLSRole: Client
    CACertificateType: ecdsa
    CertificateType: ecdsa
    PrivateKeyType: ecdsa
    CertificateSignatureAlgorithm: {ecdsa,sha256}
    CACertificateSignatureAlgorithm: {ecdsa,sha256}
    Version: TLS12
    CipherSuites: [TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256]
    Compressions: [null]
    SupportedGroups: [secp256r1]
    SignatureAlgorithms: [ecdsa_secp256r1_sha256]
  target:
    TestRole: Target
    TLSRole: Server
    LibraryName: "wolfSSL"
    LibraryVersion: "5.8.4"
    LibraryPath: "/opt/wolfssl-src/examples/server/server"
    RuntimePlatform: "linux-amd64"
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "/certs/server-ecc-cert.pem"
    PrivateKeyPath: "/certs/server-ecc-key.pem"
    CACertificateType: ecdsa
    CertificateType: ecdsa
    PrivateKeyType: ecdsa
    CertificateSignatureAlgorithm: {ecdsa,sha256}
    CACertificateSignatureAlgorithm: {ecdsa,sha256}
    Version: TLS12
    CipherSuites: [TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256]
    Compressions: [null]
    CertificateRequest: true
    ClientCertificateTypes: [ecdsa_sign]
    ClientCertificateAlgos: [ecdsa_secp256r1_sha256]
    SupportedGroups: [secp256r1]
    SignatureAlgorithms: [ecdsa_secp256r1_sha256]
