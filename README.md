# mupl

**mupl**은 [scootykins/4webm](https://github.com/scootykins/4webm)의 코드를 활용해 만든 Android 음악 플레이리스트 앱입니다.
4chan 스레드의 webm/mp4를 플레이리스트로 불러오는 4webm의 아이디어와 코드를 출발점으로, 네이티브 Android(Kotlin + Media3) 앱으로 다시 작성했습니다.

이 저장소는 4webm 원본 저장소와 관련이 없는 개인 fork이며, 4webm 원작자의 검토나 승인을 받지 않았습니다.

## 구성
| 경로 | 내용 |
|---|---|
| [`android/`](android/README.md) | Android 앱 (빌드·설치 방법, 기능, 구조) |
| [`legacy/`](legacy/README.md) | 원본 4webm Node 웹 앱 (참고용, 수정하지 않음) |

## 면책 조항
- 이 소프트웨어는 **"있는 그대로(as is)"** 제공되며, 명시적이든 묵시적이든 어떠한 보증도 하지 않습니다.
- 이 저장소의 관리자는 이 소프트웨어의 사용, 오용 또는 사용할 수 없음으로 인해 발생하는 **어떠한 손해·손실·법적 문제에 대해서도 책임지지 않습니다.**
- 앱으로 재생하거나 저장하는 콘텐츠는 제3자(4chan 이용자, 외부 사이트 등)가 올린 것입니다. 그 콘텐츠의 저작권, 적법성, 각 사이트 이용 약관 준수에 대한 책임은 전적으로 사용자에게 있습니다.
- mupl과 관리자는 4chan.org, vipvgm.net, 4webm 원작자와 어떠한 제휴 관계도 없습니다.

### Disclaimer (English)
THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED. IN NO EVENT SHALL THE MAINTAINER OF THIS REPOSITORY BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR ITS USE. All media played or saved through the app is third-party content; users are solely responsible for complying with copyright law and the terms of service of the sites they access. mupl is not affiliated with 4chan.org, vipvgm.net, or the authors of 4webm.

## 라이선스
원본 4webm은 MIT 라이선스로 배포되었습니다 (`legacy/package.json`). 4webm © scootykins and contributors.
