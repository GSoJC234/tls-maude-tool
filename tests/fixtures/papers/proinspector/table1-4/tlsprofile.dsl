TLSProfiles:
  tester:
    CACertificatePath: "/certs/ca-cert.pem"
    TestRole: Tester
    TLSRole: Client
    CertificatePath: "/certs/client-rsa-cert.pem"
    PrivateKeyPath: "/certs/client-rsa-key.pem"
    CACertificateType: rsa
    CertificateType: rsa
    PrivateKeyType: rsa
    CertificateSignatureAlgorithm: {rsa,sha256}
    Version: TLS13
    CipherSuites: [TLS_AES_128_GCM_SHA256]
    Compressions: [null]
    SupportedVersions: [TLS13]
    SupportedGroups: [secp256r1]
    KeyShares: [secp256r1]
    SignatureAlgorithms: [rsa_pss_rsae_sha256, rsa_pkcs1_sha256]
  target:
    TestRole: Target
    TLSRole: Server
    LibraryName: "wolfSSL"
    LibraryVersion: "5.1.0"
    LibraryPath: "/opt/wolfssl-src/examples/server/server"
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "/certs/server-rsa-cert.pem"
    PrivateKeyPath: "/certs/server-rsa-key.pem"
    CACertificateType: rsa
    CertificateType: rsa
    PrivateKeyType: rsa
    CertificateSignatureAlgorithm: {rsa,sha256}
    CertificateRequest: true
    Version: TLS13
    CipherSuites: [TLS_AES_128_GCM_SHA256]
    Compressions: [null]
    SupportedVersions: [TLS13]
    SupportedGroups: [secp256r1]
    SignatureAlgorithms: [rsa_pss_rsae_sha256, rsa_pkcs1_sha256]
