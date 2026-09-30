# ADR-007 Naver 뉴스 수집원 제거

상태: **Accepted** (2026-09-30). ADR-005의 "뉴스를 수집해 LLM으로 가공한 초안을 자동 게시"하는 현재 구현을 중단한다. 후속 수집원은 별도 ADR로 정한다.

## 배경

PostForge는 Naver API HUB 뉴스 검색으로 제목·요약 스니펫을 모아 pgvector에 적재하고, LLM으로 본문을 만들어 `PRODUCT_LAUNCH_NEWS`로 게시했다. 세 가지 문제가 있었다.

1. **약관.** 네이버는 2026-09-07부터 검색 API 데이터를 AI에 입력·학습·노출하는 것, 저장·캐싱하는 것, 가공·재배열해 노출하는 것을 금지했다
   ([뉴스웨이](https://www.newsway.co.kr/news/view?ud=2026090215314059117), [한국데이터경제신문](https://www.dataeconomy.co.kr/news/articleView.html?idxno=42307), [TokenPost](https://www.tokenpost.kr/news/ai/403521)).
   비상업·개인 용도 예외는 없고 유료 API HUB 전환도 같은 약관이다. 기존 이용자 유예는 2027-06-30까지다.
   현재 파이프라인은 저장(pgvector)·AI 입력(초안)·가공 노출(게시) 세 항목에 모두 걸린다. LLM 단계만 빼도 저장과 가공이 남는다.
2. **사실성.** 검색 API는 150~300자 스니펫만 준다. LLM이 그보다 긴 본문을 쓰면 원문에 없는 내용이 들어간다.
3. **저작권.** 뉴스 본문은 저작물이다. 합법 범위(제목·링크·짧은 발췌)로 줄이면 기존 RSS 리더와 차별점이 없고, 차별점을 만들면 침해에 가까워진다.
   면접에서 "저작권은 어떻게 처리했나"에 답할 수 없는 구조였다.

## 검토한 대안

| 대안 | 판단 |
| --- | --- |
| 네이버 유지 + 비상업 | 비상업은 광고·수익 조항만 해제한다. AI 입력·저장·가공 금지는 그대로다. |
| 네이버 결과를 LLM 밖에서 링크로만 노출 | 저장 금지라 조회 시마다 실시간 호출이 필요하고, AI 생성 글 옆에 노출하는 것 자체가 개정 취지와 충돌한다. |
| 언론사 RSS + 짧은 요약 | 약관상 깨끗하지만 RSS 리더와 다를 게 없다. 만들 이유가 없다. |
| Google News RSS | 구글 뉴스 약관(2006)이 개인·비상업, 재포맷 금지, 로봇 수집 금지를 명시한다. 집행 사례가 없을 뿐 허용이 아니다. |
| 기사 본문 크롤링 | 복제·2차적 저작물 작성. 통신사·언론진흥재단 계약은 법인 대상이다. |
| 유료 뉴스 API(NewsCatcher, Perigon 등) | 그들이 긁은 본문에 대한 그들 약관일 뿐 언론사 허락이 아니다. 국내 IT 언론사 커버리지도 얇다. |

## 결정

- `source` 모듈의 Naver 어댑터(`NaverNewsSourceClient`와 프로퍼티·응답·메트릭)와 뉴스 계약(`NewsSourceClient`, `NewsSourceQuery`, `NewsSourceItem`)을 삭제한다.
- 그 위에서만 동작하던 흐름을 함께 삭제한다: `IngestProductNewsUseCase`, `PublishLaunchNewsUseCase`, `LaunchNewsEligibilityPolicy`, `LaunchNewsPublishScheduler`, `LaunchNewsPostRecorder`, `LaunchNewsPostDraftGenerator`와 프롬프트, 수동 엔드포인트 `/api/admin/news-documents/manual`·`/api/admin/launch-news/manual`, `tracked_keywords` 테이블(V0003).
- 설정 `source.naver-news.*`, `ingest.news.launch.*`, 환경변수 `NAVER_API_HUB_*`·`NAVER_NEWS_ENABLED`·`INGEST_NEWS_LAUNCH_*`, 메트릭 `external_naver_fetch*`를 제거한다.
- 남기는 것: 데일리(`PublishDailyDigestUseCase`, 06:00 스케줄, `/api/admin/news/digest`)는 이미 게시된 글만 읽으므로 유지한다. `PostReferenceProvider.NAVER_NEWS`는 기존 `post_reference_links` 행의 라벨로 남기고 새 행은 만들지 않는다. 기존 게시글·벡터 데이터의 purge는 후속 수집원 ADR에서 함께 결정한다.
- `auth`의 네이버 OAuth 로그인은 검색 API와 무관한 별도 서비스라 유지한다.
- `source` 모듈은 비워 두되 삭제하지 않는다. 다음 수집원이 같은 자리에 adapter로 들어온다.

## 결과

- 파이프라인(수집 → 선별 → 초안 → 게시 → 데일리)의 뒤 두 단계와 모듈 경계는 그대로다. 수집원 교체가 `source` adapter와 `ingest` 정책 수준에서 끝난다는 것이 이번 삭제 diff로 확인된다.
- 뉴스 게시 비동기 잡 큐 작업(2026-09-28~29, 미커밋)은 `backup/async-publish-jobs` 브랜치에 보관했다. 다음 수집원에서 필요해지면 그 브랜치를 참고해 다시 설계한다.
- 후속 방향의 계획은 [docs/superpowers/plans/2026-09-30-github-releases-phase1.md](../superpowers/plans/2026-09-30-github-releases-phase1.md)에 있다. 확정되면 별도 ADR로 남긴다.
