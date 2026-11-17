// TLS-Anvil's extracted MatrixSSL 4.3.0 server profile: TLS 1.2, 12 suites, 5 groups, RSA/SHA-256.
// Keep ECDHE_RSA and static RSA suites together; the test advertises ECDH suites plus one selected RSA suite.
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
    CipherSuites: [
      TLS_ECDH_ECDSA_WITH_3DES_EDE_CBC_SHA, TLS_ECDH_ECDSA_WITH_AES_128_CBC_SHA,
      TLS_ECDH_ECDSA_WITH_AES_256_CBC_SHA, TLS_ECDHE_ECDSA_WITH_3DES_EDE_CBC_SHA,
      TLS_ECDHE_ECDSA_WITH_AES_128_CBC_SHA, TLS_ECDHE_ECDSA_WITH_AES_256_CBC_SHA,
      TLS_ECDH_RSA_WITH_AES_128_CBC_SHA, TLS_ECDH_RSA_WITH_AES_256_CBC_SHA,
      TLS_ECDHE_RSA_WITH_3DES_EDE_CBC_SHA, TLS_ECDHE_RSA_WITH_AES_128_CBC_SHA,
      TLS_ECDHE_RSA_WITH_AES_256_CBC_SHA, TLS_ECDHE_RSA_WITH_AES_128_CBC_SHA256,
      TLS_ECDHE_ECDSA_WITH_AES_256_CBC_SHA384, TLS_ECDHE_RSA_WITH_AES_256_CBC_SHA384,
      TLS_ECDH_RSA_WITH_AES_128_GCM_SHA256, TLS_ECDH_RSA_WITH_AES_256_GCM_SHA384,
      TLS_ECDHE_RSA_WITH_RC4_128_SHA, TLS_ECDHE_RSA_WITH_AES_128_GCM_SHA256,
      TLS_ECDHE_RSA_WITH_AES_256_GCM_SHA384, TLS_ECDH_ECDSA_WITH_AES_128_GCM_SHA256,
      TLS_ECDH_ECDSA_WITH_AES_256_GCM_SHA384, TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256,
      TLS_ECDHE_ECDSA_WITH_AES_256_GCM_SHA384, TLS_ECDHE_ECDSA_WITH_AES_128_CCM,
      TLS_ECDHE_ECDSA_WITH_AES_128_CBC_SHA256, TLS_ECDH_ECDSA_WITH_RC4_128_SHA,
      TLS_ECDHE_ECDSA_WITH_RC4_128_SHA, TLS_ECDH_RSA_WITH_RC4_128_SHA,
      TLS_ECDH_ECDSA_WITH_AES_128_CBC_SHA256, TLS_ECDH_ECDSA_WITH_AES_256_CBC_SHA384,
      TLS_ECDH_RSA_WITH_AES_128_CBC_SHA256, TLS_ECDH_RSA_WITH_AES_256_CBC_SHA384,
      TLS_ECDHE_PSK_WITH_AES_128_CBC_SHA256, TLS_ECDHE_ECDSA_WITH_NULL_SHA,
      TLS_ECDHE_PSK_WITH_NULL_SHA256, TLS_ECDHE_ECDSA_WITH_AES_128_CCM_8,
      TLS_ECDHE_ECDSA_WITH_AES_256_CCM_8, TLS_RSA_WITH_AES_128_CBC_SHA
    ]
    Compressions: [null]
    SignatureAlgorithms: [
      dsa_sha1, dsa_sha224, dsa_sha256, dsa_sha384,
      dsa_sha512, rsa_md5, rsa_sha1, rsa_sha224,
      rsa_sha256, rsa_sha384, rsa_sha512, ecdsa_sha1,
      ecdsa_sha224, ecdsa_sha256, ecdsa_sha384, ecdsa_sha512,
      rsa_pss_rsae_sha256, rsa_pss_rsae_sha384, rsa_pss_rsae_sha512, rsa_pss_pss_sha256,
      rsa_pss_pss_sha384, rsa_pss_pss_sha512
    ]
    SecureRenegotiation: true
  target:
    TestRole: Target
    TLSRole: Server
    LibraryName: "MatrixSSL"
    LibraryVersion: "4.3.0"
    LibraryPath: "/opt/matrixssl/apps/ssl/server"
    DockerImage: "tls-library-docker/papers-tls-anvil-case1:latest"
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "/certs/server-rsa-cert.pem"
    PrivateKeyPath: "/certs/server-rsa-key.pem"
    CACertificateType: rsa
    CertificateType: rsa
    PrivateKeyType: rsa
    CertificateSignatureAlgorithm: {rsa,sha256}
    Version: TLS12
    CipherSuites: [
      TLS_ECDHE_RSA_WITH_AES_128_CBC_SHA, TLS_ECDHE_RSA_WITH_AES_256_CBC_SHA,
      TLS_ECDHE_RSA_WITH_AES_128_CBC_SHA256, TLS_ECDHE_RSA_WITH_AES_256_CBC_SHA384,
      TLS_ECDHE_RSA_WITH_AES_128_GCM_SHA256, TLS_ECDHE_RSA_WITH_AES_256_GCM_SHA384,
      TLS_RSA_WITH_AES_128_CBC_SHA, TLS_RSA_WITH_AES_256_CBC_SHA,
      TLS_RSA_WITH_AES_128_CBC_SHA256, TLS_RSA_WITH_AES_256_CBC_SHA256,
      TLS_RSA_WITH_AES_128_GCM_SHA256, TLS_RSA_WITH_AES_256_GCM_SHA384
    ]
    SupportedGroups: [secp521r1, secp192r1, secp224r1, secp256r1, secp384r1]
    SignatureAlgorithms: [rsa_pkcs1_sha256]
    Compressions: [null]
