# 삭제 검토 대기

2026-08-20 문서 전수 분류에서 삭제후보로 판정된 파일들. **검토 후 폴더째 삭제하거나, 살릴 파일만 원위치로 되돌린다.**
되돌릴 경우 `docs/README.md`와 `docs/performance/README.md`의 인덱스 행도 함께 복원해야 한다.

판정 기준: (a) 필요없음 — 삭제된 시스템만 다루거나 참조하는 문서가 없음. (b) 개념적 — 이 코드베이스에 매이지 않은 일반 설명·템플릿.

## architecture-diagrams/ — 필요없음 6건

전부 ADR-004로 삭제된 축(가격 판정·상품 수집·Outbox Relay)을 그리고 있고, **참조하는 문서가 0건**이다(전 레포 grep 확인).

| 파일 | 삭제된 축 포함 내용 |
|---|---|
| `postforge-automation-service-activity.png` | 스윔레인이 `:catalog · :price`, ProductCollectionScheduler, PriceSnapshotService, Outbox Relay |
| `postforge-automation-service-activity-v2.png` | 위와 동일 다이어그램의 v2 export |
| `postforge-automation-service-activity-v2.svg` | OutboxRelayScheduler/OutboxRelayService/OutboxRetryService, ProductMatchingService — 4개 레인 중 2개가 삭제된 시스템 |
| `postforge-user-service-activity.png` | "가격 판정" 레인(PriceCheckController/PriceCheckService/NaverShoppingSourceClient) 통째, 구매 판단 "투표 조합", 삭제된 SemanticSearchService |
| `postforge-user-service-activity-v2.png` | 위와 동일 다이어그램의 v2 export |
| `postforge-user-service-activity-v2.svg` | PriceCheckController, "가격 판정" 스윔레인 서술 포함 |

살아있는 레인(출시뉴스 자동 게시, 조회수 동기화)만 다시 그리려면 수정보다 신규 재작성이 싸다.

## learning/ — 개념적 3건

| 파일 | 판정 근거 |
|---|---|
| `cost-capacity.md` | 대부분이 일반 계산 강좌(RPS/TPS 공식, OCI 단가, 전기세). 프로젝트 고유 수치의 정본은 `performance/k6-scenario-results.md`·`n-plus-one-analysis.md`에 따로 있다고 문서 스스로 명시 |
| `metrics-guide.md` | 3행에서 스스로 "일반적인 휴리스틱이며 PostForge의 성능을 증명하지 않는다"고 선언하는 k6/Grafana 해석 강좌. 어떤 Spring 프로젝트에도 그대로 통함 |
| `report-template.md` | 코드베이스에 매이지 않은 k6 리포트 서식. 과거 실측 리포트(`performance/2026-05-04-*.md`)가 서식 예시 역할을 이미 함 |

learning/에서 살아남은 것: `postforge-user-scenarios.md`(프로젝트 고유 시나리오, 수정 적용됨), `test-summary.md`(날짜 박힌 실측 판정 기록).
