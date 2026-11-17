TLSProfiles:
  tester:
    TestRole: Tester
    TLSRole: Server
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "/certs/server-rsa-cert.pem"
    PrivateKeyPath: "/certs/server-rsa-key.pem"
    CACertificateType: ecdsa
    CertificateType: rsa
    PrivateKeyType: rsa
    CertificateSignatureAlgorithm: {ecdsa,sha256}
    CACertificateSignatureAlgorithm: {ecdsa,sha256}
    Version: TLS13
    CipherSuites: [TLS_AES_128_GCM_SHA256]
    Compressions: [null]
    SupportedVersions: [TLS13]
    SignatureAlgorithms: [rsa_pss_rsae_sha256, ecdsa_secp256r1_sha256]
    SupportedGroups: [secp256r1]
    KeyShares: [secp256r1]
  target:
    TestRole: Target
    TLSRole: Client
    LibraryName: "wolfSSL"
    LibraryVersion: "5.1.0"
    LibraryPath: "/opt/wolfssl-src/examples/client/client"
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "/certs/client-rsa-cert.pem"
    PrivateKeyPath: "/certs/client-rsa-key.pem"
    CACertificateType: ecdsa
    CertificateType: rsa
    PrivateKeyType: rsa
    CertificateSignatureAlgorithm: {ecdsa,sha256}
    CACertificateSignatureAlgorithm: {ecdsa,sha256}
    Version: TLS13
    CipherSuites: [TLS_AES_128_GCM_SHA256]
    Compressions: [null]
    SupportedVersions: [TLS13]
    SignatureAlgorithms: [rsa_pss_rsae_sha256, ecdsa_secp256r1_sha256]
    SupportedGroups: [secp256r1]
    KeyShares: [secp256r1]
