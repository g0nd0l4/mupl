# mupl (Android)

[scootykins/4webm](https://github.com/scootykins/4webm)의 코드를 활용해 만든 Android 음악 플레이리스트 앱. 원본 Node 앱은 `../legacy/`에 참고용으로 남겨 두었다.

> 이 소프트웨어는 "있는 그대로" 제공되며, 저장소 관리자는 사용으로 인해 생기는 어떠한 결과에도 책임지지 않는다. 재생·저장하는 콘텐츠의 저작권과 각 사이트 약관 준수는 사용자 책임이다. 전문은 [루트 README의 면책 조항](../README.md#면책-조항) 참고.

## 탐색 (카탈로그 + 음악 키워드)
탐색 탭은 보드 카탈로그(기본 `/wsg/`, 30초 캐시)를 불러와 음악 관련 스레드를 추천한다.
- 키워드 칩: soundtrack, feels, gondola, YGYL, VGM, music, synth/80s, rock/metal, electronic, hip-hop, anime OP/ED, comfy/lofi, sad/lonely, dance, jazz/classical, nostalgia, cover/karaoke. 스레드 제목과 첫 글에 정규식으로 매칭하고, 지금 걸리는 스레드 수 순으로 표시하며 0개인 칩은 숨긴다
- "음악 추천" = 어느 키워드에든 걸리는 스레드를 파일 수 순으로 정렬한 목록. "전체" = 카탈로그 전체
- "+ 키워드"로 사용자 키워드(부분 문자열, 대소문자 무시)를 추가할 수 있고, 0개여도 맨 앞에 남는다
- 키워드 정의와 랭킹은 `catalog/Keywords.kt`(Android 의존 없음)에 있고, `KeywordRankerTest`가 실제 제목 형태와 확인된 오탐(Fishtank Live, Home - House)을 검증한다

## 소스
- 4chan 스레드: URL(`boards.4chan.org/wsg/thread/123`), 단축형 `/wsg/123`, 브라우저 "공유 → mupl". webm·mp4를 수집하며 API는 1 req/s로 호출한다.
- VIP (vipvgm.net JSON roster): `vip:VIP`, `vip:Mellow`, `vip:Source`, `vip:Exiled`
- 일반 URL: M3U/M3U8, XSPF, 단일 오디오/비디오 파일
- 기기 파일: 라이브러리 탭의 `+` (SAF, 영구 권한)

## 구조
| 경로 | 역할 |
|---|---|
| `source/` | 입력을 `List<Track>`로 바꾸는 `Source` 구현체들 |
| `playback/PlaybackService.kt` | Media3 `MediaSessionService`: 백그라운드 재생, 알림, 비디오 트랙 비활성화, 오류 곡 건너뛰기 |
| `save/AudioRemuxer.kt` | `MediaExtractor` + `MediaMuxer`로 오디오만 remux (Opus/Vorbis → webm, AAC → m4a). 실패 시 원본 보관, 오디오가 없으면 저장 거부 |
| `save/TrackSaver.kt` | 순차 다운로드 → remux → 라이브러리 등록. 세션별 remux/원본/무음/실패 통계. 트랙당 200 MB 상한 (Content-Length와 실제 수신 바이트 둘 다 검사, 초과 시 부분 파일 삭제) |
| `library/LibraryStore.kt` | `files/library.json` 하나에 트랙과 플레이리스트 저장 |
| `backup/BackupManager.kt` | zip 백업: `library.json` + `playlists/*.m3u8` + (선택) `audio/*` |

## 빌드
JDK 17 이상, Android SDK(platform 37.2) 필요.

```powershell
cd android
.\gradlew.bat assembleRelease
.\gradlew.bat assembleDebug
```

빌드 출력은 Nextcloud 동기화를 피하려고 `%LOCALAPPDATA%\mupl-build\`에 생긴다 (`build.gradle.kts` 참고).
- release: `%LOCALAPPDATA%\mupl-build\app\outputs\apk\release\app-release.apk`
- debug: `%LOCALAPPDATA%\mupl-build\app\outputs\apk\debug\app-debug.apk`

release 빌드는 개인 설치용으로 debug 키로 서명된다. 배포할 때는 별도 keystore로 교체할 것.

## 알려진 제약 (2026-11-28 에뮬레이터 실측)
- `MediaMuxer`(WebM)는 Opus의 OpusHead를 다시 쓰면서 pre-skip을 0으로 만들고, multistream(3ch 이상) channel mapping을 깨뜨린다. 그래서 pre-skip은 원본 값을 다시 패치하고, 3ch 이상 Opus는 원본을 보관한다.
- 백업을 가져올 때 기존 플레이리스트에 없는 곡은 원래 위치가 아니라 끝에 붙는다.

## 설치
- USB: `adb install -r $env:LOCALAPPDATA\mupl-build\app\outputs\apk\release\app-release.apk`
- 또는 APK 파일을 폰으로 옮겨 "출처를 알 수 없는 앱" 허용 후 설치
