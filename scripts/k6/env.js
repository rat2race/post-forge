// API 부하 테스트 스크립트들이 공통으로 쓰는 k6 실행 환경값입니다.
// 값은 shell env로 넘깁니다. 예: BASE_URL=... ACCESS_TOKEN=... k6 run ...
function envValue(name, fallback) {
  const value = __ENV[name];
  return value === undefined || value === "" ? fallback : value;
}

export const BASE_URL = envValue("BASE_URL", "http://localhost:8080").replace(/\/+$/, "");
export const ACCESS_TOKEN = envValue("ACCESS_TOKEN", "");
