// Per-finding endpoint profile for TLS-Anvil Table 2 case08; this directory is an independent run unit.
TLSProfiles:
  tester:
    TestRole: Tester
    NodeId: N1.SI
    TLSRole: Server
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "/certs/server-ecc-cert.pem"
    PrivateKeyPath: "/certs/server-ecc-key.pem"
    CACertificateType: rsa
    CertificateType: ecdsa
    PrivateKeyType: ecdsa
    CertificateSignatureAlgorithm: {ecdsa,sha256}
    Version: TLS12
    CipherSuites: [TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256]
    Compressions: [null]
    SupportedGroups: [secp256r1]
    SignatureAlgorithms: [ecdsa_secp256r1_sha256]
  target:
    TestRole: Target
    TLSRole: Client
    LibraryName: "wolfSSL"
    LibraryVersion: "4.5.0"
    LibraryPath: "/opt/wolfssl-src/examples/client/client"
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "/certs/client-rsa-cert.pem"
    PrivateKeyPath: "/certs/client-rsa-key.pem"
    CACertificateType: rsa
    CertificateType: rsa
    PrivateKeyType: rsa
    CertificateSignatureAlgorithm: {rsa,sha256}
    Version: TLS12
    CipherSuites: [TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256]
    Compressions: [null]
    SupportedGroups: [secp256r1]
    SignatureAlgorithms: [ecdsa_secp256r1_sha256, rsa_pkcs1_sha224]
