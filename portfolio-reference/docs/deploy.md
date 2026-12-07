# 배포 계획 (AWS)

> ⚠️ **아직 배포하지 않았습니다.** AWS 계정과 비용이 드는 작업이라 직접 진행해야 합니다. 이 문서는 순서와 주의점만 정리합니다.

## 목표 구성

```
인터넷 ──80/443──▶ EC2 (Docker: app 컨테이너)
                     │
                     ├──3306──▶ RDS MySQL 8.4        (외부 접근 차단, EC2에서만)
                     └──6379──▶ ElastiCache Redis 7  (외부 접근 차단, EC2에서만)
```

## 순서

1. **RDS MySQL** 만들기 — DB 이름 `item_exchange`, 퍼블릭 액세스 **끔**. 마스터 비밀번호는 코드·git에 절대 적지 않는다.
2. **ElastiCache Redis** 만들기 — 클러스터 모드 끔, 노드 1개.
3. **EC2** 만들기 — Docker 설치. 이미지는 둘 중 하나로 가져온다.
   - (쉬움) EC2에서 저장소를 받아 `docker build`
   - (다음 단계) GitHub Actions가 이미지를 빌드해 레지스트리(GHCR/ECR)에 올리고, EC2는 `docker pull`
4. EC2에 환경 변수 파일 만들기 (예: `~/app.env`, 권한 600). `.env.example` 과 같은 항목:
   - `DB_URL=jdbc:mysql://<RDS 엔드포인트>:3306/item_exchange?serverTimezone=Asia/Seoul&characterEncoding=UTF-8`
   - `DB_USERNAME`, `DB_PASSWORD`, `REDIS_HOST=<ElastiCache 엔드포인트>`, `JWT_SECRET`
5. 실행: `docker run -d --restart unless-stopped -p 80:8080 --env-file ~/app.env item-exchange`
6. 확인: `http://<EC2 주소>/actuator/health` → `{"status":"UP"}`
7. (선택) 도메인 + HTTPS: ALB + ACM 인증서, 또는 Nginx + Let's Encrypt

## 보안 체크리스트

- [ ] RDS · ElastiCache 퍼블릭 액세스 끔
- [ ] 보안 그룹: 3306 · 6379 는 **EC2 보안 그룹에서 오는 것만** 허용
- [ ] SSH(22)는 내 IP만 허용
- [ ] `JWT_SECRET`, DB 비밀번호는 EC2의 env 파일이나 AWS Parameter Store에. git에는 절대 올리지 않는다.
- [ ] 운영에서는 Swagger를 끄거나(`springdoc.api-docs.enabled=false`, `springdoc.swagger-ui.enabled=false`) 접근을 제한한다.
- [ ] 운영자 계정은 DB에서 직접 권한을 준다: `UPDATE users SET role = 'ADMIN' WHERE email = '...';`

## CD(자동 배포)는 다음 단계

지금 CI는 **테스트 + 이미지 빌드까지만** 한다. (`.github/workflows/portfolio-reference-ci.yml`)
다음 단계: main에 머지되면 이미지를 레지스트리에 올리고 → EC2에서 받아 재시작 (SSH 배포 또는 AWS CodeDeploy).

## 비용 주의

- 프리 티어·크레딧 조건은 가입 시점마다 다르다. 만들기 전에 요금 페이지에서 확인한다.
- 실습이 끝나면 RDS · ElastiCache · EC2 를 꼭 **삭제(또는 중지)** 한다. 켜 두기만 해도 요금이 나간다.
