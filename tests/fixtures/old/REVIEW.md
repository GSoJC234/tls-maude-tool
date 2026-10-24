# `old/` fixture 전면 재검토

검토일: 2026-10-22

## 범위와 판단 기준

`old/` 아래 CVE fixture 31개를 확인했다. 각 폴더의
`assumed_scenario.tester_scenario`, `deviation.dsl`, `tlsprofile.dsl`을 서로
대조하고, 같은 CVE 번호의 `/Users/gsojc234/git/TLS-Library/docker/old`
Dockerfile과 실행 바이너리 설정도 확인했다. 목적은 취약점 재현이 아니라
TLS-Maude-Tool이 프로토콜 입력과 동작 차이를 표현할 수 있는지 점검하는
것이다.

## 검증 결과

- 31개 프로파일과 31개 BehaviorDeviation 문서를 파싱했다.
- 31개 시나리오를 DSL 변환 후 Java 코드로 컴파일했다.
- 31개 모두 byte-reference를 lowering하고 시나리오의 참조 이름과 바인딩을
  확인했으며, BehaviorDeviation renderer까지 통과했다.
- 해석 가능한 값은 일반 TLS-Profile/BehaviorDeviation 값으로 유지했다.
  byte-reference는 실제 opaque payload가 필요한 네 fixture만 사용한다.
- `deviation.dsl`의 주석은 문법이 허용하는 곳에서만 사용했다. 시나리오와
  TLS-Profile은 해당 loader가 지원하지 않는 주석을 제거했다.

## Fixture별 대응 검토

`MATCH`는 시나리오 입력과 deviation의 변경 지점이 대응함을 뜻한다.
`APPROX`는 시나리오의 외부 동작은 대응하지만 내부 구현 결함을 현재 모델로
표현할 수 없어 추상 상태 표시만 남긴 경우다. `GAP`은 해당 결함을 나타낼
표현이 없어 deviation을 비워 두었다.

| CVE | Scenario ↔ BehaviorDeviation 검토 | TLS-Profile / Docker 검토 |
| --- | --- | --- |
| CVE-2021-44718 | `MATCH`: 서버 방향 ClientHello를 다시 보내는 handshake type과 상태 복구가 대응한다. | WolfSSL 5.0.0 클라이언트, TLS 1.2 설정이 Docker와 맞는다. suite를 typed deviation 값으로 변경했으며, formal Maude model에는 해당 suite symbol이 없다. |
| CVE-2022-38152 | `MATCH`: context clear 다음 두 번째 ClientHello가 resumption으로 표시된다. use-after-free 자체는 프로토콜 상태가 아니다. | WolfSSL 5.4.0 전용 `clear_server` 경로와 서버 역할을 사용한다. 일반 TLS-Library runner가 이 custom binary를 실행할 수 있는지 별도 확인이 필요하다. |
| CVE-2022-38153 | `MATCH`: 마지막의 32번째 티켓을 크게 생성하고 deviation의 `larger` 길이 분류와 맞춘다. | WolfSSL 5.3.0 전용 prefill-client와 TLS 1.2 설정이 Docker와 맞는다. Dockerfile의 `COPY` 원본 경로는 저장소 안에서 찾지 못했다. |
| CVE-2022-39173 | `MATCH`: 재개 및 HRR 후 ClientHello 두 곳에 13개 중복 cipher suite를 둔다. | WolfSSL 5.4.0 서버, TLS 1.3 역할/버전이 일치한다. |
| CVE-2023-3724 | `MATCH`: HRR 뒤 ServerHello에서 key_share를 빼고 클라이언트 검사를 생략한다. | WolfSSL 5.6.0 클라이언트 설정과 TLS 1.3 시나리오가 일치한다. |
| CVE-2023-45199 | `APPROX`: key-share 길이 분류와 parser 종료만 표현한다. 실제 초과 길이의 public-key 바이트 및 메모리 복사는 모델에 없다. | MbedTLS 3.4.1 서버 경로가 Docker와 일치한다. 해당 버전의 로컬 이미지 매핑은 없다. |
| CVE-2023-6936 | `GAP`: scenario의 `splitHandshakeRecord(..., 10)`이 분할을 표현한다. callback 로그의 OOB read는 프로토콜 동작이 아니므로 deviation을 비웠다. | WolfSSL 5.6.4 서버와 TLS 1.3이 일치한다. 로컬 이미지가 현재 호스트에서 컨테이너 프로세스를 시작하지 못했다. |
| CVE-2023-6937 | `GAP`: scenario가 ServerHello부터 Finished까지를 한 plaintext record에 합친다. 모델에 record-boundary 검사가 없어 임의 `noCheck`를 두지 않았다. | WolfSSL 5.6.4 클라이언트 역할과 TLS 1.3이 Docker 설정과 맞는다. 로컬 이미지 매핑은 없다. |
| CVE-2024-0901 | `MATCH`: empty TLSInnerPlaintext를 `invalidByteRef(B0)`로 표현하고 deviation도 같은 바이트에 연결한다. | WolfSSL 5.6.6 서버와 TLS 1.3이 맞는다. 이 inner-plaintext 필드는 현재 Maude 모델에는 없다. |
| CVE-2024-23744 | `APPROX`: 확장 없는 첫 ClientHello와 일반 두 번째 ClientHello에 두 번째 handshake의 poisoned-context 표시를 대응한다. context reset/reuse 수명은 없다. | MbedTLS 3.5.1 서버와 TLS 1.3 설정이 Docker와 맞는다. 로컬 이미지 매핑은 없다. |
| CVE-2024-28836 | `APPROX`: TLS 1.3 전용 서버에 TLS 1.2 ClientHello를 보내고 fallback dispatch 상태를 표시한다. 무한 루프는 표현하지 않는다. | MbedTLS 3.5.2 서버의 고정 설정과 TLS 1.2 입력이 맞는다. 로컬 이미지 매핑은 없다. |
| CVE-2024-30166 | `APPROX`: ticket 재개 ClientHello와 PSK 사용을 맞춘다. terminated 상태는 overread 자체가 아니라 결과 표시다. | MbedTLS 3.5.1 서버, TLS 1.3이 맞는다. 로컬 이미지 매핑은 없다. |
| CVE-2024-5814 | `MATCH`: 서버가 ClientHello에 없는 cipher suite를 선택하고 클라이언트의 선택 검사를 생략한다. | WolfSSL 5.7.0 클라이언트 및 TLS 1.3 제안/TLS 1.2 선택 상황과 맞는다. |
| CVE-2025-11933 | `MATCH`: 세 CKS extension을 만들고 중복 extension 검사 3을 생략한다. | WolfSSL 5.8.2 서버 설정과 일치한다. 로컬 컨테이너 시작은 실패했다. |
| CVE-2025-11934 | `MATCH`: CertificateRequest에 없는 ECDSA/SHA-256 CertificateVerify를 보낸다. | WolfSSL 5.8.2 클라이언트 설정 및 TLS 1.3과 맞는다. |
| CVE-2025-11935 | `MATCH`: PSK-DHE 재개에서 ServerHello key_share를 빼고 관련 검사를 생략한다. | WolfSSL 5.8.2 클라이언트 및 재개 설정과 맞는다. |
| CVE-2025-11936 | `MATCH`: 같은 그룹의 KeyShareEntry 두 개와 해당 검사를 생략한다. | WolfSSL 5.8.2 서버 설정과 맞는다. 로컬 컨테이너 시작은 실패했다. |
| CVE-2025-12889 | `MATCH`: SHA-256 CertificateRequest 후 RSA/SHA-1 CertificateVerify를 보낸다. | WolfSSL 5.8.2 서버와 TLS 1.2 설정이 맞는다. |
| CVE-2025-6395 | `MATCH`: ticket 재개와 HRR 뒤 두 번째 ClientHello의 PSK 제거가 대응한다. | GnuTLS 3.8.9 서버 설정과 맞는다. 로컬 이미지 매핑은 없다. |
| CVE-2026-1584 | `MATCH`: 재개 ClientHello의 binder를 잘못된 symbolic MAC 값으로 바꾼다. binder는 고정 길이 opaque 바이트로 다뤄야 한다는 요구가 없어 byte-reference를 쓰지 않았다. | GnuTLS 3.8.11 서버와 TLS 1.3이 Docker와 맞는다. |
| CVE-2026-25834 | `MATCH`: 클라이언트가 ECDSA/SHA-512만 제안하고 서버가 SHA-256 ServerKeyExchange를 보낸다. signature field alias가 없어 해당 필드에만 raw Maude escape를 쓴다. | MbedTLS 4.0.0 클라이언트 역할로 수정해 Docker 방향과 맞췄다. |
| CVE-2026-2645 | `MATCH`: TLS 1.2에서 ClientKeyExchange 전에 CertificateVerify를 보내며, deviation은 메시지 handler dispatch를 표시한다. | WolfSSL 버전을 Dockerfile과 같이 5.9.0으로 맞췄다. 기존 검증표의 5.8.2 관찰은 역사적 결과이며 이 버전 변경으로 재검증한 결과가 아니다. |
| CVE-2026-2673 | `APPROX`: secp384r1 우선 제안과 secp256r1 예측 공유를 둔다. OpenSSL `DEFAULT` 그룹 튜플은 flat group 목록으로 표현할 수 없다. | OpenSSL 3.5.5 서버 프로파일과 TLS 1.3 설정이 Docker와 맞는다. 로컬 이미지 매핑은 없다. |
| CVE-2026-3230 | `MATCH`: HRR 뒤 ServerHello의 key_share를 빼고 모델의 zero-secret 경로 및 check omission을 표현한다. | WolfSSL 5.8.4 클라이언트 설정이 Docker와 맞는다. |
| CVE-2026-34873 | `APPROX`: ticket 재개, HRR 뒤 TLS 1.2 fallback ClientHello, target continuation을 표현한다. `masterSecret`은 내부 필드라 raw Maude escape가 필요하고, 이를 통한 실제 키 합의는 모델 밖이다. | MbedTLS 4.0.0 서버와 TLS 1.3/TLS 1.2 cipher 제안이 Docker와 맞는다. |
| CVE-2026-3549 | `MATCH`: ClientHello의 ECH payload를 `invalidByteRef(B0)`로 두고 deviation이 같은 바이트를 가리킨다. 모델에 typed ECH payload 필드는 없다. | WolfSSL 5.8.4 custom `ech_server`와 맞춘다. tester 인증서 경로의 상대 경로를 `/certs/...`로 수정했다. Dockerfile의 `COPY` 원본 경로는 저장소 안에서 찾지 못했다. |
| CVE-2026-3849 | `MATCH`: EncryptedExtensions의 ECH retry-config opaque payload를 `invalidByteRef(B0)`로 둔다. 모델에 retry-config 필드는 없다. | WolfSSL 5.8.4 custom `retry_client`와 맞춘다. Dockerfile의 `COPY` 원본 경로는 저장소 안에서 찾지 못했다. |
| CVE-2026-42010 | `MATCH`: RSA-PSK key와 NUL을 포함한 PSK identity를 각기 `byteRef`/`invalidByteRef`로 바인딩한다. | GnuTLS 3.8.12 전용 서버 바이너리와 TLS 1.2 설정이 필요하다. Dockerfile의 `COPY` 원본 경로는 저장소 안에서 찾지 못했고 로컬 이미지 매핑도 없다. |
| CVE-2026-5260 | `GAP`: scenario가 RSA ClientKeyExchange까지 보낸다. PKCS#11 key selection과 짧은 복호화 premaster 결과를 표현할 수 없어 deviation을 비웠다. | GnuTLS 3.8.12 및 PKCS#11 빌드 설정은 Docker와 맞지만 TLS-Profile에는 provider/token 설정이 없다. 로컬 이미지 매핑은 없다. |
| CVE-2026-55962 | `MATCH`: post-handshake CertificateRequest 뒤 Certificate/CertificateVerify 없이 Finished를 보낸다. deviation은 해당 server state를 받아들이는 것으로 표시한다. | WolfSSL 5.9.1 custom PHA server와 맞춘다. |
| CVE-2026-6412 | `MATCH`: MD5 서명 인증서를 포함한 서버 flight를 보내고 클라이언트 인증서 검사를 생략한다. | WolfSSL 5.9.1 클라이언트와 TLS 1.3 설정이 맞는다. |

모든 `byte(...)`/`invalidByte(...)` 사용은 위 opaque payload 또는 키 재료에
한정했다. 나머지는 symbolic term, typed DSL 값, 또는 raw Maude escape를
사용했다. 전체 mapping 및 byte-reference 표는 상위의
[`BEHAVIOR_DEVIATION_INDEX.md`](../BEHAVIOR_DEVIATION_INDEX.md)에 있다.

## 로컬 첫 메시지 전송 확인

2026-10-22에 `tls-maude-tool`과 TLS-Library Docker target을 내부 전용
Docker 네트워크에서 실행했다. 포트 4443이 실제로 열릴 때까지 대기한 뒤,
시나리오에서 처음 발생한 도구의 TLS `MESSAGE_SENT`만 확인했다. 취약점 입력
시퀀스의 나머지 단계는 보내지 않았다.

| 결과 | 건수 | CVE |
| --- | ---: | --- |
| 첫 메시지 전송 확인 | 10 | CVE-2021-44718 (`ServerHello`), CVE-2022-38153 (`ServerHello`), CVE-2022-39173 (`ClientHello`), CVE-2023-3724 (`ServerHello`), CVE-2024-5814 (`ServerHello`), CVE-2025-11935 (`ServerHello`), CVE-2026-1584 (`ClientHello`), CVE-2026-25834 (`ServerHello`), CVE-2026-2645 (`ClientHello`), CVE-2026-6412 (`ServerHello`) |
| 로컬 image mapping 없음 | 9 | CVE-2023-45199, CVE-2023-6937, CVE-2024-23744, CVE-2024-28836, CVE-2024-30166, CVE-2025-6395, CVE-2026-2673, CVE-2026-42010, CVE-2026-5260 |
| target가 20초 안에 listen하지 않음 | 4 | CVE-2022-38152, CVE-2026-34873, CVE-2026-3549, CVE-2026-55962 |
| Docker target process 시작 실패 | 4 | CVE-2023-6936, CVE-2024-0901, CVE-2025-11933, CVE-2025-11936 |
| 실행 후 첫 메시지 전송을 관찰하지 못함 | 4 | CVE-2025-11934, CVE-2025-12889, CVE-2026-3230, CVE-2026-3849 |

10건은 실제 메시지 전송을 확인했다. 나머지 21건은 각각 이미지 선택 부재,
listener 미준비, container 시작 실패, 또는 메시지 미관찰로 남았다. 이 결과는
목표 동작이 취약한지 여부를 말해주지 않는다. 현재 local image mappings와
TLS-Library runner를 보완한 뒤 다시 확인해야 한다.

## 수정 내역

- 시나리오와 TLS-Profile에서 파서가 지원하지 않는 주석을 제거했다.
- CVE-2026-25834의 client/server 방향을 Docker 바이너리 설정에 맞췄다.
- CVE-2026-2645 target 버전을 5.9.0으로 맞췄다.
- TLS-Library runner가 요구하는 CA/certificate/private-key 경로가 빠진 target
  profile 8개를 보완했다.
- CVE-2026-3549 tester 인증서의 상대 경로를 `/certs/...`로 고쳤다.
- CVE-2026-1584 binder를 singleton Maude list term으로 명시했다.
- CVE-2021-44718의 cipher-suite sequence를 raw Maude 문자열에서 typed list 값으로 바꿨다.
- CVE-2023-6937과 CVE-2026-5260에서 원인 동작과 직접 대응하지 않는 deviation
  marker를 제거하고, 표현 불가능한 동작은 빈 specification으로 남겼다.
- CVE-2023-6936은 callback memory-read가 현재 프로토콜 모델에 없으므로 기존과
  같이 deviation을 비워 두었다.
- target-side CA/certificate/private-key 경로가 없던 프로파일 8개를 보완했다:
  CVE-2021-44718, CVE-2022-38152, CVE-2022-39173, CVE-2023-6937,
  CVE-2026-2645, CVE-2026-3549, CVE-2026-55962, CVE-2026-6412.

## 한계

여기서 `MATCH`는 입력 scenario와 fixture DSL 표현의 대응을 뜻한다. 로컬 첫
메시지 전송은 해당 Docker target이 시작되고 실행 인자가 맞는 경우에만
확인한다. 어느 결과도 CVE 취약점 재현, exploitation, 또는 취약점 영향의
검증으로 해석하지 않는다.
