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
    SupportedGroups: [secp256r1]
    SignatureAlgorithms: [rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256]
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
    Version: TLS12
    CipherSuites: [TLS_ECDHE_RSA_WITH_AES_128_GCM_SHA256]
    Compressions: [null]
    SupportedGroups: [secp256r1]
    SignatureAlgorithms: [rsa_pkcs1_sha256]
