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
    Version: TLS13
    SupportedVersions: [TLS13, TLS12, TLS12, TLS12, TLS12, TLS12, TLS12, TLS12, TLS12, TLS12, TLS12, TLS12, TLS12, TLS12, TLS12, TLS12]
    CipherSuites: [TLS_AES_128_GCM_SHA256]
    Compressions: [null]
    SupportedGroups: [secp256r1]
    SignatureAlgorithms: [rsa_pss_rsae_sha256, ecdsa_secp256r1_sha256]
    KeyShares: [secp256r1]
  target:
    TestRole: Target
    TLSRole: Server
    LibraryName: "MatrixSSL"
    LibraryVersion: "4.5.1 (Docker source commit 69b5f2c6c335ebc18a131822660bbfa536dcf5d2)"
    LibraryPath: "/opt/matrixssl/apps/ssl/server"
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "/certs/server-rsa-cert.pem"
    PrivateKeyPath: "/certs/server-rsa-key.pem"
    CACertificateType: rsa
    CertificateType: rsa
    PrivateKeyType: rsa
    CertificateSignatureAlgorithm: {rsa,sha256}
    Version: TLS13
    SupportedVersions: [TLS12, TLS13]
    CipherSuites: [TLS_AES_128_GCM_SHA256]
    Compressions: [null]
    SupportedGroups: [secp256r1]
    SignatureAlgorithms: [rsa_pss_rsae_sha256]
    KeyShares: [secp256r1]
