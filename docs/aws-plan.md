# AWS 배포 계획 (문서만, 아직 아무것도 만들지 않음)

요금 확인일: 2026-12-25. 서울 리전(ap-northeast-2), 온디맨드, 미국 달러, 세금 제외. 아래 "출처"의 AWS 공식 자료에서 확인한 단가만 적었다. 월 요금은 단가 × 730시간으로 직접 계산했다.

## 결론

**EC2 1대 + RDS를 추천한다.** 지금 규모(앱 1개, 사용자 적음)에는 Fargate의 장점이 거의 없고, 계산한 월 요금이 약 $45 대 $69로 더 싸다. 이미 만든 Docker 이미지를 그대로 쓰므로 나중에 Fargate로 옮기기도 쉽다.

**MySQL은 8.4로 만든다.** (로컬과 테스트는 2026-12-26에 8.4로 올렸다) RDS의 MySQL 8.0은 2026-07-31에 표준 지원이 끝났다. 지금 8.0으로 만들면 연장 지원 요금이 vCPU당 시간당 $0.12 붙는다. vCPU 2개인 db.t4g.micro라면 월 약 $175로, DB 서버값($18.25)의 9배가 넘는다.

## 비교

| | EC2 + RDS | ECS Fargate + RDS |
|---|---|---|
| 무엇인가 | 가상 컴퓨터 1대를 빌려 직접 Docker를 돌린다 | 컨테이너만 맡기면 AWS가 알아서 실행한다 |
| 서버 관리 | OS 업데이트, 디스크, Docker를 직접 관리 | 관리할 서버가 없다 |
| 배포 | 접속해서 새 이미지로 다시 켠다. 잠깐 끊긴다 | 새 버전을 띄운 뒤 바꿔 끼운다 |
| 앱이 죽으면 | Docker 재시작 설정으로 살린다. 서버가 죽으면 직접 복구 | ECS가 새로 띄운다 |
| 늘리기 | 직접 서버를 추가하고 로드밸런서를 붙인다 | 개수만 바꾸면 된다 |
| 배울 것 | 리눅스, 보안 그룹 | 거기에 ECR, ECS, ALB, IAM 역할까지 |
| 예상 월 요금 | **약 $45** | **약 $69** |

두 방법 모두 여러 대로 늘리려면 세션 저장소부터 바꿔야 한다. 지금은 세션이 앱 메모리에 있어서 서버마다 로그인이 따로 논다. 스케줄러는 여러 대가 동시에 돌아도 같은 UPDATE라 결과가 같다.

## 월 요금 계산

**EC2 + RDS**

| 항목 | 단가 | 월 |
|---|---|---|
| EC2 t3.small (2GB) 1대 | $0.026/시간 | $18.98 |
| 디스크 gp3 20GB | $0.0912/GB·월 | $1.82 |
| 공인 IPv4 1개 | $0.005/시간 | $3.65 |
| RDS MySQL db.t4g.micro, Single-AZ | $0.025/시간 | $18.25 |
| RDS 저장 공간 gp3 20GB | $0.131/GB·월 | $2.62 |
| 합계 | | **$45.32** |

**ECS Fargate + RDS**

| 항목 | 단가 | 월 |
|---|---|---|
| Fargate 0.5 vCPU (x86) | $0.04656/vCPU·시간 | $16.99 |
| Fargate 메모리 1GB | $0.00511/GB·시간 | $3.73 |
| 태스크의 공인 IPv4 1개 | $0.005/시간 | $3.65 |
| 로드밸런서(ALB) | $0.0225/시간 | $16.43 |
| ALB의 공인 IPv4 2개 (가용 영역 2곳) | $0.005/시간 × 2 | $7.30 |
| RDS (위와 같음) | | $20.87 |
| 이미지 저장소 ECR 0.5GB | $0.10/GB·월 | $0.05 |
| 합계 | | **$69.02** |

- 넣지 않은 것: 데이터 전송, ALB 사용량(LCU당 시간당 $0.008), 로그, 백업 초과분, 도메인. 실제 청구액은 이보다 많을 수 있다.
- t3.small을 고른 이유: 로컬에서 앱 컨테이너가 약 530MB를 썼다. 1GB 서버는 여유가 적다. t4g.small($0.0208/시간)이 더 싸지만 ARM용 이미지를 따로 만들어야 한다.
- 새 계정은 가입 때 $100, 활동을 하면 최대 $100의 크레딧을 더 받는다. 무료 플랜은 6개월이 지나거나 크레딧을 다 쓰면 끝나고, 쓸 수 있는 서비스가 제한된다. 위 구성이 모두 무료 플랜에서 되는지는 확인하지 못했다.
- RDS는 멈춰도 7일 뒤 자동으로 다시 켜지고, 멈춘 동안에도 저장 공간 요금이 나온다. 안 쓸 거면 멈추지 말고 스냅샷을 남기고 삭제한다.

## 배포 순서 (EC2 + RDS)

돈이 드는 것은 4번부터다.

1. **MySQL 8.4로 올리기. (완료, 2026-12-26, [기록](progress.md)의 7번)** `docker-compose.yml`과 테스트 설정의 `mysql:8.0`을 8.4로 바꾸고 전체 테스트를 돌린다. 버전이 8.0인지 확인하는 테스트도 같이 고쳐야 한다. 기존 로컬 볼륨은 백업하고 올린다.
2. **코드 준비.** 테이블 생성을 `ddl-auto=update`에서 Flyway로 바꾸고, HTTPS에서만 쿠키를 보내도록 `SERVER_SERVLET_SESSION_COOKIE_SECURE=true`를 배포 환경변수에 넣는다.
3. **계정 안전장치.** 루트 계정에 MFA를 켜고, 일할 때 쓸 IAM 사용자를 따로 만들고, 예산 알림(AWS Budgets)을 건다.
4. **보안 그룹 2개.** 앱용은 80·443만 전체에 연다. DB용은 3306을 앱용 보안 그룹에서만 받는다. SSH 포트는 열지 않고 Session Manager로 접속한다.
5. **RDS 만들기.** MySQL 8.4, db.t4g.micro, Single-AZ, 퍼블릭 액세스 "아니요", 자동 백업 켜기. 시간대가 맞는지 확인한다.
6. **EC2 만들기.** t3.small에 Docker를 설치하고 고정 IP(Elastic IP)를 붙인다.
7. **이미지 올리기.** GitHub Actions에서 이미지를 만들어 ECR에 올린다. EC2에는 이미지를 받을 권한만 있는 IAM 역할을 준다. AWS 키를 저장소에 넣지 않고 OIDC로 연결한다.
8. **비밀값 넣기.** DB 비밀번호와 첫 관리자 비밀번호는 SSM Parameter Store에 두고 실행할 때 환경변수로 넣는다.
9. **HTTPS.** 도메인을 연결하고, 앱 앞에 Caddy나 nginx를 두어 인증서를 붙인다. 앱의 8080은 밖으로 열지 않는다. 프론트는 같은 도메인 아래에 둔다(예: `comin.example`, `api.comin.example`). 전혀 다른 도메인이면 `SameSite=Lax` 쿠키가 전송되지 않아 로그인이 안 된다.
10. **확인.** 가입 → 로그인 → 예약 → 같은 시간 예약 409 → 남의 예약 삭제 403. `/actuator`가 밖에서 안 보이는지, RDS에 밖에서 접속이 안 되는지도 본다.
11. **되돌리기 연습.** 이미지에 커밋 번호로 태그를 붙여 두고, 문제가 생기면 이전 태그로 다시 켠다. RDS 스냅샷 복원도 한 번 해 본다.
12. **정리.** 끝나면 EC2, RDS, Elastic IP, 디스크, 스냅샷, ECR 이미지를 지운다. 쓰지 않는 공인 IP도 요금이 같다.

## Fargate로 옮길 때

앱을 2개 이상 띄우거나, 끊김 없는 배포가 필요하거나, 서버 관리가 부담될 때 옮긴다. RDS와 이미지는 그대로 쓴다.
순서: 세션을 Redis나 DB로 옮기기 → ALB와 대상 그룹 → ECS 태스크 정의(비밀값은 Parameter Store에서) → 서비스 만들기 → 도메인을 ALB로 변경 → EC2 삭제.

## 출처

단가(서울 리전, AWS가 공개하는 공식 가격 목록):
- [EC2·디스크](https://pricing.us-east-1.amazonaws.com/offers/v1.0/aws/AmazonEC2/current/ap-northeast-2/index.csv) (약 200MB)
- [RDS](https://pricing.us-east-1.amazonaws.com/offers/v1.0/aws/AmazonRDS/current/ap-northeast-2/index.csv) · [Fargate](https://pricing.us-east-1.amazonaws.com/offers/v1.0/aws/AmazonECS/current/ap-northeast-2/index.csv) · [ALB](https://pricing.us-east-1.amazonaws.com/offers/v1.0/aws/AWSELB/current/ap-northeast-2/index.csv) · [공인 IPv4](https://pricing.us-east-1.amazonaws.com/offers/v1.0/aws/AmazonVPC/current/ap-northeast-2/index.csv) · [ECR](https://pricing.us-east-1.amazonaws.com/offers/v1.0/aws/AmazonECR/current/ap-northeast-2/index.csv)

설명 페이지:
- [Fargate 요금](https://aws.amazon.com/fargate/pricing/) · [VPC 요금(공인 IPv4)](https://aws.amazon.com/vpc/pricing/) · [프리 티어](https://docs.aws.amazon.com/awsaccountbilling/latest/aboutv2/free-tier.html)
- [RDS MySQL 버전별 지원 기간](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/MySQL.Concepts.VersionMgmt.html) · [RDS 멈추기](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/USER_StopInstance.html)
