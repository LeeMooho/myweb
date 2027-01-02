import { createContext, useContext, useEffect, useState, type ReactNode } from 'react';

const en = {
  home: 'Projects', board: 'Community', login: 'Sign in', signup: 'Create account', logout: 'Sign out',
  profile: 'My account', language: 'Language', brandLine: 'A space for making things.',
  heroTag: 'BUILD · LEARN · SHARE', heroTitle: 'Ideas become real\none project at a time.',
  heroText: 'A collection of things I build, lessons I learn, and conversations worth keeping.',
  explore: 'Explore the community', selected: 'Selected projects', source: 'View source', download: 'Download app',
  webTitle: 'A place to connect', webDesc: 'A web project for sharing ideas and conversations.',
  mobileTitle: 'MyWeb, on the go', mobileDesc: 'An Android companion for a connected everyday.',
  gameTitle: 'Stack and Slide', gameDesc: 'A playful experiment in balance, built with Unity.',
  boardTitle: 'The conversation starts here.', boardText: 'Share a discovery, ask a question, or leave a thought.',
  newPost: 'Write a post', search: 'Search', searchPlaceholder: 'Find something interesting…',
  all: 'All fields', title: 'Title', content: 'Content', writer: 'Author', date: 'Date', views: 'Views',
  empty: 'A fresh page, waiting for your first story.', noResults: 'No posts found. Try another search.',
  previous: 'Previous', next: 'Next', page: 'Page', total: 'posts', loading: 'Loading…', retry: 'Try again',
  back: 'Back to community', edit: 'Edit', remove: 'Delete', cancel: 'Cancel', save: 'Save post',
  confirmDelete: 'Delete this post and its attachments?', attachments: 'Attachments', addFiles: 'Add files',
  fileHint: 'PNG, JPEG, GIF or PDF · up to 10 MiB each · 5 files per post',
  replace: 'Replace', writing: 'A thought worth sharing.', editTitle: 'Make it your own.',
  titlePlaceholder: 'Give your story a title', contentPlaceholder: 'What would you like to share?',
  username: 'Username', password: 'Password', confirmPassword: 'Confirm password', name: 'Display name',
  email: 'Email', phone: 'Phone (optional)', check: 'Check availability', available: 'This username is available.',
  signupTitle: 'Make yourself at home.', loginTitle: 'Good to see you again.',
  authText: 'Your ideas have a place here.', signupDone: 'Account created. You can sign in now.',
  passwordHint: '9+ characters with a letter, number and symbol; maximum 72 UTF-8 bytes.',
  usernameHint: '3–40 lowercase letters, numbers, underscores or hyphens.',
  mismatch: 'The passwords do not match.', sessionRequired: 'Sign in to continue.',
  saving: 'Saving…', footer: 'Made with curiosity. Shared with you.', accountText: 'Your community profile.',
  attachmentLimit: 'Choose at most five files.', updated: 'Updated', error: 'Something went wrong.',
  AUTH_REQUIRED: 'Please sign in again.', FORBIDDEN: 'You cannot perform this action. If your session expired, sign in again.',
  LOGIN_FAILED: 'Check your username and password.', USERNAME_TAKEN: 'That username is already in use.',
  INVALID_INPUT: 'Please check your input.', INVALID_USERNAME: 'Use 3–40 letters, numbers, underscores or hyphens.',
  INVALID_PASSWORD: 'Your password does not meet the requirements.', INVALID_EMAIL: 'Enter a valid email address.',
  FILE_TOO_LARGE: 'The file is empty or larger than 10 MiB.', INVALID_FILENAME: 'That filename is not allowed.',
  INVALID_FILE: 'The file could not be read.', FILE_TYPE_UNSUPPORTED: 'Only PNG, JPEG, GIF and PDF files are supported.',
  INVALID_ATTACHMENTS: 'Check the selected attachments.', NOT_FOUND: 'This item no longer exists.',
  EDIT_CONFLICT: 'This post changed elsewhere. Your draft is kept here. Open the post in another tab before retrying.',
  RATE_LIMITED: 'Too many requests. Wait a minute and try again.', NETWORK_ERROR: 'Unable to connect. Try again.',
  STORAGE_UNAVAILABLE: 'File storage is temporarily unavailable. Try again.', INTERNAL_ERROR: 'The server could not complete this request.'
};
type Key = keyof typeof en;
const ko: Record<Key, string> = {
  home:'프로젝트',board:'게시판',login:'로그인',signup:'회원가입',logout:'로그아웃',profile:'내 정보',language:'언어',
  brandLine:'만들고, 배우고, 나누는 공간.',heroTag:'BUILD · LEARN · SHARE',
  heroTitle:'생각이 하나씩,\n프로젝트가 되는 곳.',heroText:'직접 만든 것들과 그 과정에서 배운 것들.\n그리고 함께 이어가는 작은 이야기들을 모았습니다.',
  explore:'게시판 둘러보기',selected:'만들어 온 프로젝트',source:'소스 코드 보기',download:'앱 다운로드',
  webTitle:'이야기가 모이는 웹',webDesc:'아이디어와 일상을 나누며 함께 만들어 가는 웹 프로젝트.',
  mobileTitle:'손안에서 만나는 MyWeb',mobileDesc:'언제 어디서나 연결되는 Android 애플리케이션.',
  gameTitle:'Stack and Slide',gameDesc:'쌓고, 움직이고, 균형을 찾는 Unity 게임 프로젝트.',
  boardTitle:'작은 이야기에서 시작해요.',boardText:'새로운 발견, 궁금한 질문, 나누고 싶은 생각을 남겨 주세요.',
  newPost:'글 쓰기',search:'검색',searchPlaceholder:'어떤 이야기를 찾고 있나요?',all:'전체',title:'제목',content:'내용',writer:'작성자',date:'작성일',views:'조회',
  empty:'아직 비어 있는 공간, 첫 이야기를 남겨 주세요.',noResults:'검색 결과가 없습니다. 다른 검색어를 입력해 보세요.',
  previous:'이전',next:'다음',page:'페이지',total:'개의 글',loading:'불러오는 중…',retry:'다시 시도',back:'게시판으로',
  edit:'수정',remove:'삭제',cancel:'취소',save:'저장하기',confirmDelete:'게시글과 첨부파일을 삭제할까요?',
  attachments:'첨부파일',addFiles:'파일 추가',fileHint:'PNG, JPEG, GIF, PDF · 파일당 10 MiB · 최대 5개',replace:'교체',
  writing:'나누고 싶은 이야기가 있나요?',editTitle:'이야기를 다듬어 주세요.',titlePlaceholder:'이야기의 제목을 적어 주세요',contentPlaceholder:'자유롭게 이야기를 나눠 주세요.',
  username:'아이디',password:'비밀번호',confirmPassword:'비밀번호 확인',name:'이름',email:'이메일',phone:'전화번호 (선택)',
  check:'중복 확인',available:'사용할 수 있는 아이디입니다.',signupTitle:'새로운 이야기에 함께해요.',loginTitle:'다시 만나 반가워요.',
  authText:'당신의 생각이 머물 수 있는 공간.',signupDone:'가입이 완료되었습니다. 로그인해 주세요.',
  passwordHint:'영문·숫자·특수문자를 포함해 9자 이상, UTF-8 기준 최대 72바이트.',usernameHint:'영문 소문자·숫자·밑줄·하이픈 3~40자.',
  mismatch:'비밀번호가 일치하지 않습니다.',sessionRequired:'로그인 후 이용해 주세요.',saving:'저장 중…',
  footer:'호기심으로 만들고, 함께 나눕니다.',accountText:'게시판에서 사용하는 내 프로필입니다.',attachmentLimit:'파일은 최대 5개까지 선택할 수 있습니다.',
  updated:'수정일',error:'문제가 발생했습니다.',AUTH_REQUIRED:'다시 로그인해 주세요.',FORBIDDEN:'이 작업을 수행할 수 없습니다. 세션이 만료되었다면 다시 로그인해 주세요.',
  LOGIN_FAILED:'아이디와 비밀번호를 확인해 주세요.',USERNAME_TAKEN:'이미 사용 중인 아이디입니다.',INVALID_INPUT:'입력 내용을 확인해 주세요.',
  INVALID_USERNAME:'아이디는 영문·숫자·밑줄·하이픈 3~40자로 입력해 주세요.',INVALID_PASSWORD:'비밀번호 조건을 확인해 주세요.',INVALID_EMAIL:'올바른 이메일을 입력해 주세요.',
  FILE_TOO_LARGE:'빈 파일이거나 10 MiB를 초과했습니다.',INVALID_FILENAME:'사용할 수 없는 파일 이름입니다.',INVALID_FILE:'파일을 읽을 수 없습니다.',
  FILE_TYPE_UNSUPPORTED:'PNG, JPEG, GIF, PDF 파일만 지원합니다.',INVALID_ATTACHMENTS:'첨부파일 선택을 확인해 주세요.',NOT_FOUND:'삭제되었거나 존재하지 않는 항목입니다.',
  EDIT_CONFLICT:'다른 곳에서 글이 수정되었습니다. 입력 내용은 유지됩니다. 새 탭에서 최신 글을 확인해 주세요.',
  RATE_LIMITED:'요청이 많습니다. 1분 후 다시 시도해 주세요.',NETWORK_ERROR:'연결할 수 없습니다. 다시 시도해 주세요.',
  STORAGE_UNAVAILABLE:'파일 저장소를 사용할 수 없습니다. 잠시 후 다시 시도해 주세요.',INTERNAL_ERROR:'서버에서 요청을 처리하지 못했습니다.'
};
const ja: Record<Key,string> = {
  home:'プロジェクト',board:'掲示板',login:'ログイン',signup:'新規登録',logout:'ログアウト',profile:'アカウント',language:'言語',
  brandLine:'つくり、学び、分かち合う場所。',heroTag:'BUILD · LEARN · SHARE',heroTitle:'ひとつずつ、\nアイデアをかたちに。',
  heroText:'つくったもの、学んだこと。\nそして、ここから始まる小さな会話。',explore:'掲示板を見る',selected:'プロジェクト',source:'ソースを見る',download:'アプリをダウンロード',
  webTitle:'つながるウェブ',webDesc:'アイデアと会話を共有するウェブプロジェクト。',mobileTitle:'手のひらの MyWeb',mobileDesc:'いつでもつながる Android アプリ。',
  gameTitle:'Stack and Slide',gameDesc:'積んで、動かして、バランスを楽しむ Unity ゲーム。',
  boardTitle:'小さな会話を、ここから。',boardText:'発見や質問、伝えたい思いを投稿してください。',newPost:'投稿する',search:'検索',searchPlaceholder:'どんな話を探していますか？',
  all:'すべて',title:'タイトル',content:'本文',writer:'投稿者',date:'投稿日',views:'閲覧',empty:'最初の投稿をお待ちしています。',noResults:'検索結果がありません。',
  previous:'前へ',next:'次へ',page:'ページ',total:'件',loading:'読み込み中…',retry:'再試行',back:'掲示板へ',edit:'編集',remove:'削除',cancel:'キャンセル',save:'保存',
  confirmDelete:'投稿と添付ファイルを削除しますか？',attachments:'添付ファイル',addFiles:'ファイルを追加',fileHint:'PNG・JPEG・GIF・PDF / 各10 MiB / 最大5個',
  replace:'置き換え',writing:'伝えたいことを書いてみませんか？',editTitle:'投稿を編集する',titlePlaceholder:'タイトルを入力',contentPlaceholder:'本文を入力',
  username:'ユーザー名',password:'パスワード',confirmPassword:'パスワード確認',name:'表示名',email:'メール',phone:'電話番号（任意）',check:'利用可能か確認',
  available:'このユーザー名は利用できます。',signupTitle:'新しい会話に参加しよう。',loginTitle:'おかえりなさい。',authText:'あなたの思いが集まる場所。',
  signupDone:'登録が完了しました。ログインしてください。',passwordHint:'英字・数字・記号を含む9文字以上、UTF-8で72バイト以下。',usernameHint:'英小文字・数字・_・-の3〜40文字。',
  mismatch:'パスワードが一致しません。',sessionRequired:'ログインしてください。',saving:'保存中…',footer:'好奇心からつくり、みんなと共有する。',
  accountText:'コミュニティで使用するプロフィールです。',attachmentLimit:'ファイルは最大5個です。',updated:'更新日',error:'エラーが発生しました。',
  AUTH_REQUIRED:'再度ログインしてください。',FORBIDDEN:'この操作はできません。セッション切れの場合は再度ログインしてください。',LOGIN_FAILED:'ユーザー名とパスワードを確認してください。',
  USERNAME_TAKEN:'このユーザー名は使用されています。',INVALID_INPUT:'入力内容を確認してください。',INVALID_USERNAME:'ユーザー名の形式を確認してください。',
  INVALID_PASSWORD:'パスワードの条件を確認してください。',INVALID_EMAIL:'有効なメールアドレスを入力してください。',FILE_TOO_LARGE:'空のファイル、または10 MiBを超えています。',
  INVALID_FILENAME:'無効なファイル名です。',INVALID_FILE:'ファイルを読み取れません。',FILE_TYPE_UNSUPPORTED:'PNG・JPEG・GIF・PDFのみ対応しています。',
  INVALID_ATTACHMENTS:'添付ファイルを確認してください。',NOT_FOUND:'項目が見つかりません。',EDIT_CONFLICT:'他の場所で更新されました。下書きは保持されています。別のタブで最新の投稿を確認してください。',
  RATE_LIMITED:'1分後に再試行してください。',NETWORK_ERROR:'接続できません。再試行してください。',STORAGE_UNAVAILABLE:'ストレージが利用できません。再試行してください。',
  INTERNAL_ERROR:'サーバーが処理できませんでした。'
};
const dictionaries = { ko, en, ja };
type Language = keyof typeof dictionaries;
const Context = createContext({ lang: 'ko' as Language, setLang: (_: Language) => {}, t: (key: string): string => key });
export function I18n({children}: {children: ReactNode}) {
  const [lang,setLang]=useState<Language>(() => {
    const value=localStorage.getItem('myweb-language');
    return value==='jp' ? 'ja' : value==='en'||value==='ja' ? value : 'ko';
  });
  useEffect(()=>{localStorage.setItem('myweb-language',lang);document.documentElement.lang=lang;},[lang]);
  return <Context.Provider value={{lang,setLang,t:(key)=>dictionaries[lang][key as Key] ?? key}}>{children}</Context.Provider>;
}
export const useI18n = () => useContext(Context);
