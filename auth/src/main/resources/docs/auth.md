### 동시성

[일반 로그인]

1. 비밀번호 변경, 닉네임 변경을 동시에 한다면? 또는 중복 요청을 하면
- 동시에 진행되지 않도록 Race Condition 상태를 낙관적 락으로 해결함
- 매번 요청되는게 아니기 때문에 엄격하게 비관적 락을 적용하지 않고 낙관적 락으로 관리함

> 낙관적 락을 적용하면 @Transaction 범위는 동시성 제어가 가능함  
비밀번호 변경 요청이 트랜잭션 커밋된다면 version이 바뀌고 중복 요청은 예외로 처리함 (OptimisticLock exception 409 conflict)  
-> 글로벌 핸들러로 잡아서 에러메시지 매핑해서 보내면 될듯  
다른 요청인데 같은 DB UPDATE를 필요로 하는 요청이여도 똑같이 적용됨

2. 회원가입 요청을 동시에 받을 때
3. 메일 인증 중복 요청을 하면

[OAuth2 로그인]

1. 신규 사용자가 OAuth2로 접근할때 중복 요청을 보낸다면?
- 첫번째 요청에서 사용자가 생성되고 두번째 요청에서 Unique constraint 에러가 생길 수 있음. 그래서 get-or-create를 해야함
- 두번째 요청에서 처리된 요청이라면 바로 응답해주는 것
- 근데 두번째 요청이 안오게 막을 수 없나?
- 레디스 TTL 걸어서 막을 수 있을 것 같음. -> 성능 좀 보고 해야할 듯

[기타] 
1. 일반 회원가입과 OAuth2 회원가입의 email이 같을 경우

### 장애
1. 메일 인증을 요청했는데 메일이 안 왔을 경우

### 보안
1. 전역에서 사용 가능한 Security Context에 password 같은 credential 값을 넣는게 맞을까?
- CredentialsContainer 구현하면 UserDetails password 값은 삭제 가능할 것 같음
- 인증할때 사용되는 CustomUserDetails를 두고 따로 내부적으로 사용하는 AuthenticatedAccount를 만들어서 관리함

> CustomUserDetails는 username, password 기반으로 처리를 하고 AuthenticationManager에서 인증을 진행하려면 저 포맷이 필수임  
그리고 username을 식별값으로 잡기에는 시멘틱 값이기 때문에 값의 변동이 생길 수 있음  
그래서 값이 변동되지 않은 식별값이자 PK인 id를 쓰기로 함 (AuthenticatedAccount에는 accountId값 밖에 없음)

> CustomUserDetails를 로그인 인증을 위한 재료로 사용하고 AuthenticatedAccount를 인증 이후 요청처리용으로 분리  
그래서 ID/PW -> CustomUserDetails로 만들어서 AuthenticationManager / DaoAuthenticationProvider을 사용하여 인증  
인증 성공 시 SecurityContext에 AuthenticatedAccount를 넣음 -> 내부에서 PK값인 account_id 기반으로 요청 처리를 함

### 성능
1. 사용자 기능을 쓸 때마다 Account DB 조회를 해야하나?
- 접속중인 사용자는 캐시로 넣을까 생각 중임

### 사용자 경험
1. 제약 조건 예외 DataIntegrityViolationException 발생 시 어떤 제약 조건 오류이고 어떤 입력값 때문에 생긴 오류인지 파악을 못하나?
- 따로 핸들러가 필요하고 세부적으로 조정이 필요할 것 같음