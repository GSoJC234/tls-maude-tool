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
    SignatureAlgorithms: [rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256, rsa_pkcs1_sha256]
  target:
    TestRole: Target
    TLSRole: Server
    LibraryName: "LibreSSL"
    LibraryVersion: "2.9.0"
    LibraryPath: "/opt/libressl/bin/openssl"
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
