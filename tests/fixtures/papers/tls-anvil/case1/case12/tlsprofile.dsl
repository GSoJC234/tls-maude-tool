// Per-finding endpoint profile for TLS-Anvil Table 2 case12; this directory is an independent run unit.
TLSProfiles:
  tester:
    TestRole: Tester
    TLSRole: Server
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "/certs/server-rsa-cert.pem"
    PrivateKeyPath: "/certs/server-rsa-key.pem"
    CACertificateType: rsa
    CertificateType: rsa
    PrivateKeyType: rsa
    CertificateSignatureAlgorithm: {rsa,sha256}
    Version: TLS13
    CipherSuites: [TLS_AES_256_GCM_SHA384]
    Compressions: [null]
  target:
    TestRole: Target
    TLSRole: Client
    LibraryName: "MatrixSSL"
    LibraryVersion: "4.3.0"
    LibraryPath: "/opt/matrixssl/apps/ssl/client"
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "/certs/client-rsa-cert.pem"
    PrivateKeyPath: "/certs/client-rsa-key.pem"
    CACertificateType: rsa
    CertificateType: rsa
    PrivateKeyType: rsa
    CertificateSignatureAlgorithm: {ecdsa,sha256}
    Version: TLS13
    CipherSuites: [TLS_AES_256_GCM_SHA384]
    Compressions: [null]
