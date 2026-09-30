# 테스트 데이터 삽입

## 대량 데이터

`bulk-seed.sql`은 PostgreSQL의 `generate_series()`로 데이터를 직접 생성한다.
별도 라이브러리나 애플리케이션 실행이 필요하지 않으며, 현재 Flyway 마이그레이션
`V0000`~`V0002`가 적용된 **개발/부하 테스트 전용 DB**에서 실행한다.

기본값은 아래 각 테이블에 **100만 행씩, 총 1,100만 행 추가**다.


| 대상      | 테이블                    | 생성 내용                                |
| ------- | ---------------------- | ------------------------------------ |
| 계정      | `accounts`             | USER 계정, 로그인 비밀번호 없음                 |
| 계정 권한   | `account_roles`        | 계정당 USER 권한 1개                       |
| 게시글     | `posts`                | 3종 게시글 유형, 7종 분야, 임의 작성 시각·조회수·본문 길이 |
| 태그      | `post_tags`            | 게시글당 태그 1개                           |
| 댓글      | `comments`             | 루트 댓글과 1단계 대댓글, 같은 게시글에 연결           |
| 게시글 좋아요 | `post_like`            | 게시글당 1개, 게시글 like_count와 일치          |
| 댓글 좋아요  | `comment_like`         | 댓글당 1개, 댓글 like_count와 일치            |
| 첨부파일    | `post_file`            | PNG 메타데이터만 생성, 실제 S3 파일은 생성하지 않음     |
| 출처 링크   | `post_reference_links` | 중복 없는 example.invalid URL            |
| 수집 키워드  | `tracked_keywords`     | 비활성 상태로 생성하여 자동 외부 수집 방지             |
| 벡터 저장소  | `vector_store`         | 무작위 1024차원 벡터와 문서 메타데이터              |


벡터 저장소는 JPA 엔티티는 아니지만 프로젝트의 영속 데이터이므로 포함한다.
벡터는 저장·검색 부하 테스트용이며 의미 기반 검색 품질 평가에는 사용할 수 없다.
첨부파일 다운로드와 링크 접속 역시 실제 리소스를 제공하지 않는다.

### 실행

앱과 DB 쓰기 작업을 중지한 뒤 프로젝트 루트에서 실행한다.
컨테이너 내부의 `POSTGRES_USER`/`POSTGRES_DB`를 사용하므로 `.env`를 쉘에 로드할 필요가 없다.

```bash
# 각 테이블 100만 행 (기본값)
docker exec -i postforge-db sh -c \
  'exec psql -X -U "$POSTGRES_USER" -d "$POSTGRES_DB"' \
  < scripts/bulk-seed.sql 
# 먼저 각 테이블 100행으로 확인
docker exec -i postforge-db sh -c \
  'exec psql -X -U "$POSTGRES_USER" -d "$POSTGRES_DB" -v rows=100' \
  < scripts/bulk-seed.sql

# 관계형 테이블은 각각 100만 행, 벡터는 생략 (총 1,000만 행)
docker exec -i postforge-db sh -c \
  'exec psql -X -U "$POSTGRES_USER" -d "$POSTGRES_DB" -v rows=1000000 -v vector_rows=0' \
  < scripts/bulk-seed.sql

# 로컬 psql을 쓸 경우 libpq의 PGHOST/PGPORT/PGDATABASE/PGUSER/PGPASSWORD 설정 사용
psql -X -v rows=1000000 -v vector_rows=10000 -f scripts/bulk-seed.sql
```

`rows`는 양의 정수, `vector_rows`는 0 이상 `rows` 이하의 정수다.
`vector_rows`를 생략하면 `rows`와 동일하다.

기존 행을 삭제하거나 수정하지 않는다. 재실행하면 새로운 데이터셋을 **추가**한다.
식별자는 시퀀스로 발급하며, 기존 수동 ID 삽입으로 뒤처진 시퀀스를 보정한다.
계정·URL·키워드에는 실행별 UUID를 붙여 재실행 충돌을 피한다.

전체 삽입은 단일 트랜잭션이며 오류 발생 시 삽입 데이터는 롤백된다.
PostgreSQL 시퀀스 변경은 롤백되지 않아 ID 간격은 남을 수 있다.
적재 중 해당 테이블의 다른 쓰기 작업은 잠금으로 대기하며, 잠금 확보가 5초를 넘으면 중단한다.
완료 후 `ANALYZE`로 통계를 갱신한다.

100만 개의 1024차원 벡터는 float 값만 약 4.1GB다. HNSW 인덱스·본문·나머지 테이블·WAL·임시 공간이
추가로 필요하므로 전용 DB의 여유 디스크를 확보한다. HNSW 인덱스를 유지하면서 삽입하므로
벡터 적재는 오래 걸릴 수 있다. 단계별 처리 시간과 마지막 삽입 건수가 출력된다.
실행 시간과 전체 디스크 사용량은 하드웨어에 따라 달라진다.

### 검증

```bash
bash scripts/test-bulk-seed.sh
```

Docker의 임시 `pgvector:0.8.2-pg18-trixie` 컨테이너에 실제 마이그레이션을 적용하고
테이블별 건수, 재실행, 기존 행 보존, 시퀀스, FK/유일성 제약, 대댓글 관계,
좋아요 집계, 벡터 차원, 입력값 검증을 확인한다. 테스트 종료 시 컨테이너를 삭제한다.
애플리케이션 DB에는 접속하지 않는다. 이 검증은 소량의 정확성 검사이며
100만 행 단위의 실행 시간·용량 벤치마크는 아니다.

## 화면 확인용 소량 데이터

`local-demo-seed.sql`은 기존 화면 데모용 시드다. 로그인 계정과 실행법은 해당 파일 상단 참조.

## 운영 DB 정리

`prune-unexpected-tables.sql`은 마이그레이션(V0000~V0004)이 만들지 않은 public 테이블·뷰·독립 시퀀스·사용자 타입을
찾는다. 예전 `ddl-auto=create` 시절 Hibernate가 남긴 옛 엔티티 테이블 정리용이며, 앱은 남는 객체를 검사하지 않으므로
정리 전후로 앱 동작은 같고 재시작도 필요 없다.

기본은 조회만 하고 DROP 문을 출력한다. `-v apply=1`을 주면 그 DROP 문을 한 트랜잭션으로 실행한다.
예상 테이블이 예상 밖 테이블을 FK로 참조하면 실행 전에 중단하므로, 그 컬럼·FK를 먼저 정리한 뒤 다시 실행한다.
새 마이그레이션이 테이블을 추가하면 스크립트의 expected 목록도 갱신한다.

```bash
# 1. 백업
docker exec postforge-db sh -c 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc' > postforge-$(date +%F).dump
# 2. 조회 — 지울 대상과 위험 FK 확인
docker exec -i postforge-db sh -c 'exec psql -X -U "$POSTGRES_USER" -d "$POSTGRES_DB"' < scripts/prune-unexpected-tables.sql
# 3. 검토 후 실행
docker exec -i postforge-db sh -c 'exec psql -X -U "$POSTGRES_USER" -d "$POSTGRES_DB" -v apply=1' < scripts/prune-unexpected-tables.sql
```

