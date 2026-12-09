import Foundation

struct L {
    static var shareColorWhite: String { tr("白色", "白色", "白色", "White", "白") }
    static var shareColorDefault: String { tr("默认颜色", "預設顏色", "預設顏色", "Default color", "標準色") }
    static var shareColorPink: String { tr("粉色", "粉紅色", "粉紅色", "Pink", "ピンク") }
    static var shareColorOrange: String { tr("橙色", "橙色", "橙色", "Orange", "オレンジ") }
    static var shareColorYellow: String { tr("黄色", "黃色", "黃色", "Yellow", "黄色") }
    static var shareColorGreen: String { tr("绿色", "綠色", "綠色", "Green", "緑") }
    static var shareColorBlue: String { tr("蓝色", "藍色", "藍色", "Blue", "青") }
    static var shareColorPurple: String { tr("紫色", "紫色", "紫色", "Purple", "紫") }
    static var shareColorBlack: String { tr("黑色", "黑色", "黑色", "Black", "黒") }
    static var shareCropAvatar: String { tr("调整头像", "調整頭像", "調整頭像", "Adjust Avatar", "アバターを調整") }
    static var shareCropBackground: String { tr("调整背景", "調整背景", "調整背景", "Adjust Background", "背景を調整") }
    static var shareUseAvatar: String { tr("使用头像", "使用頭像", "使用頭像", "Use Avatar", "アバターを使用") }
    static var shareUseBackground: String { tr("使用背景", "使用背景", "使用背景", "Use Background", "背景を使用") }
    static var shareSelectBackground: String { tr("选择背景图片", "選擇背景圖片", "選擇背景圖片", "Choose Background Image", "背景画像を選択") }
    static var shareChangeBackground: String { tr("更换背景图片", "更換背景圖片", "更換背景圖片", "Change Background Image", "背景画像を変更") }
    static var shareRemoveBackground: String { tr("移除图片", "移除圖片", "移除圖片", "Remove Image", "画像を削除") }
    static var shareUnset: String { tr("未设置", "未設定", "未設定", "Not Set", "未設定") }
    static var shareNoTags: String { tr("还没有标签", "還沒有標籤", "還沒有標籤", "No tags yet", "タグはまだありません") }
    static var shareNoDecorations: String { tr("请返回卡片资料添加 QQ 人装饰", "請返回卡片資料新增 QQ 人裝飾", "請返回卡片資料新增 QQ 人裝飾", "Add character stickers in the card details", "カード情報でステッカーを追加してください") }
    static var shareTooMuch: String { tr("内容有点多，建议精简简介", "內容有點多，建議精簡簡介", "內容有點多，建議精簡簡介", "There is a lot of content. Try shortening your bio.", "内容が多いため、自己紹介を短くしてください") }
    static var shareLowContrast: String { tr("这颜色可能看不清", "這顏色可能看不清", "這顏色可能看不清", "This color may be hard to read", "この色は読みにくい可能性があります") }
    static var shareMixed: String { tr("混合", "混合", "混合", "Mixed", "混在") }
    static var shareReset: String { tr("复位", "復位", "重設", "Reset", "リセット") }
    static var shareZoom: String { tr("放大预览", "放大預覽", "放大預覽", "Enlarge Preview", "プレビューを拡大") }
    static var shareCloseZoom: String { tr("关闭预览", "關閉預覽", "關閉預覽", "Close Preview", "プレビューを閉じる") }
    static var shareEditAvatar: String { tr("头像，更换头像", "頭像，更換頭像", "頭像，更換頭像", "Avatar, change avatar", "アバター、変更") }
    static var shareEditName: String { tr("名称，编辑名称", "名稱，編輯名稱", "名稱，編輯名稱", "Name, edit name", "名前、編集") }
    static var shareEditBio: String { tr("简介，编辑简介", "簡介，編輯簡介", "簡介，編輯簡介", "Bio, edit bio", "自己紹介、編集") }
    static var cardDecorations: String { tr("QQ人装饰", "QQ人裝飾", "QQ人裝飾", "Character Stickers", "キャラクターステッカー") }
    static var cardDecoration: String { tr("装饰图", "裝飾圖", "裝飾圖", "Sticker", "ステッカー") }
    static var cardDecorationsHint: String { tr("最多放 3 张透明底人物图，可分别调整角度和大小。图片保存在本机，不参与在线交换；开启多设备同步后会随卡片同步。", "最多放 3 張透明底人物圖，可分別調整角度和大小。圖片儲存在本機，不參與線上交換；開啟多裝置同步後會隨卡片同步。", "最多放 3 張透明底人物圖，可分別調整角度和大小。圖片儲存在本機，不參與線上交換；開啟多裝置同步後會隨卡片同步。", "Add up to 3 transparent character images and adjust each one's angle and size. Images stay on this device and aren't shared through online exchange; they sync with the card when multi-device sync is on.", "背景透過のキャラクター画像を3枚まで追加し、それぞれ角度とサイズを調整できます。画像は端末内に保存され、オンライン交換には含まれません。マルチデバイス同期を有効にするとカードと一緒に同期されます。") }
    static var cardDecorationRotation: String { tr("旋转角度", "旋轉角度", "旋轉角度", "Rotation", "回転角度") }
    static var cardDecorationSize: String { tr("大小", "大小", "大小", "Size", "サイズ") }
    static var cardDecorationReset: String { tr("恢复角度与大小", "還原角度與大小", "還原角度與大小", "Reset Angle and Size", "角度とサイズをリセット") }
    static var cardDecorationImportFailed: String { tr("这张图片无法读取，请换一张试试。", "這張圖片無法讀取，請換一張試試。", "這張圖片無法讀取，請換一張試試。", "Could not read this image. Try another one.", "この画像を読み込めません。別の画像をお試しください。") }
    static var cardDecorationEmptyHint: String { tr("还没有图片，点「选择图片」添加一张透明底人物图。", "還沒有圖片，點「選擇圖片」新增一張透明底人物圖。", "還沒有圖片，點「選擇圖片」新增一張透明底人物圖。", "No image yet. Tap Choose Image to add a transparent character image.", "まだ画像がありません。「画像を選択」から背景透過のキャラクター画像を追加してください。") }
    static var cardDecorationOnCard: String { tr("在卡面上调整", "在卡面上調整", "在卡面上調整", "Adjust on Card", "カード上で調整") }
    static var cardDecorationOverlap: String { tr("安全区内", "安全區內", "安全區內", "In safe zones", "セーフエリア内") }
    static var cardDecorationOverlapLimit: String { tr("上限 30%", "上限 30%", "上限 30%", "limit 30%", "上限 30%") }
    static var cardDecorationDropRejected: String { tr("超出安全区限制，已放回原位。", "超出安全區限制，已放回原位。", "超出安全區限制，已放回原位。", "Over the safe-zone limit. Moved back.", "セーフエリアの上限を超えたため、元の位置に戻しました。") }
    static var cardDecorationHomeHint: String { tr("点「在卡面上调整」后，直接在首页卡片上拖动 QQ 人。", "點「在卡面上調整」後，直接在首頁卡片上拖動 QQ 人。", "點「在卡面上調整」後，直接在首頁卡片上拖動 QQ 人。", "Tap Adjust on Card, then drag the character stickers directly on the home card.", "「カード上で調整」をタップし、ホーム画面のカード上でキャラクターを直接ドラッグします。") }
    static var cardDecorationDragHint: String { tr("拖动摆放 · 双指缩放旋转", "拖動擺放 · 雙指縮放旋轉", "拖動擺放 · 雙指縮放旋轉", "Drag to place · Pinch to scale and rotate", "ドラッグで配置 · ピンチで拡大縮小・回転") }
    static var cardDecorationPortrait: String { tr("竖屏位置", "直向位置", "直向位置", "Portrait position", "縦向きの位置") }
    static var cardDecorationLandscape: String { tr("横屏位置", "橫向位置", "橫向位置", "Landscape position", "横向きの位置") }
    static var cardDecorationOrientationGuide: String { tr("iPad / 折叠屏可分别设置横屏和竖屏位置：旋转设备后再进一次卡面调整即可。", "iPad / 摺疊螢幕可分別設定橫向和直向位置：旋轉裝置後再進一次卡面調整即可。", "iPad / 摺疊螢幕可分別設定橫向和直向位置：旋轉裝置後再進一次卡面調整即可。", "On iPad and foldables you can set portrait and landscape positions separately. Rotate the device and open the on-card editor again.", "iPad や折りたたみ端末では縦向きと横向きの位置を別々に設定できます。端末を回転して、もう一度カード上で調整してください。") }
    static var cardDecorationSetPortraitHint: String { tr("横屏位置已保存。转到竖屏后再调一次竖屏位置。", "橫向位置已儲存。轉到直向後再調一次直向位置。", "橫向位置已儲存。轉到直向後再調一次直向位置。", "Landscape position saved. Rotate to portrait and adjust the portrait position.", "横向きの位置を保存しました。縦向きに回転して、縦向きの位置も調整してください。") }
    static var cardDecorationSetLandscapeHint: String { tr("竖屏位置已保存。转到横屏后再调一次横屏位置。", "直向位置已儲存。轉到橫向後再調一次橫向位置。", "直向位置已儲存。轉到橫向後再調一次橫向位置。", "Portrait position saved. Rotate to landscape and adjust the landscape position.", "縦向きの位置を保存しました。横向きに回転して、横向きの位置も調整してください。") }
    static var tagKindWork: String { tr("作品", "作品", "作品", "Work", "作品") }
    static var tagKindCharacter: String { tr("角色", "角色", "角色", "Character", "キャラクター") }
    static var tagKindGroup: String { tr("组合", "組合", "組合", "Group", "グループ") }
    static var tagKindRating: String { tr("等级", "等級", "等級", "Rating", "レーティング") }
    static var tagFavorites: String { tr("收藏", "收藏", "收藏", "Favorites", "お気に入り") }
    static var tagFavorite: String { tr("收藏 Tag", "收藏 Tag", "收藏 Tag", "Favorite Tag", "お気に入りに追加") }
    static var tagUnfavorite: String { tr("取消收藏", "取消收藏", "取消收藏", "Remove Favorite", "お気に入りから削除") }
    static var tagRequestNew: String { tr("申请收录 Tag", "申請收錄 Tag", "申請收錄 Tag", "Request a Tag", "タグの追加を申請") }
    static var tagRequestName: String { tr("角色 / Tag 名称", "角色 / Tag 名稱", "角色 / Tag 名稱", "Character / Tag Name", "キャラクター・タグ名") }
    static var tagRequestIP: String { tr("所属作品 / IP", "所屬作品 / IP", "所屬作品 / IP", "Work / IP", "作品名") }
    static var tagRequestColors: String { tr("建议配色（选填）", "建議配色（選填）", "建議配色（選填）", "Suggested Colors (Optional)", "希望する配色（任意）") }
    static var tagRequestSource: String { tr("参考链接（选填）", "參考連結（選填）", "參考連結（選填）", "Reference URL (Optional)", "参考URL（任意）") }
    static var tagOutbox: String { tr("上报记录", "回報紀錄", "回報紀錄", "Report Outbox", "報告履歴") }
    static var tagQueued: String { tr("待提交", "待提交", "待提交", "Pending", "送信待ち") }
    static var tagSending: String { tr("正在提交", "正在提交", "正在提交", "Sending", "送信中") }
    static var tagRetry: String { tr("重试", "重試", "重試", "Retry", "再試行") }
    static var tagQueueSaved: String { tr("已保存，等待提交", "已儲存，等待提交", "已儲存，等待提交", "Saved, Pending Submission", "保存済み・送信待ち") }
    static var tagQueueEmpty: String { tr("暂无上报记录", "暫無回報紀錄", "暫無回報紀錄", "No Reports", "報告はありません") }
    static var tagCancelPending: String { tr("取消待提交上报", "取消待提交回報", "取消待提交回報", "Cancel Pending Report", "送信待ちの報告を取り消す") }
    static var tagQueueSaveFailed: String { tr("无法保存上报，请保留表单并重试。", "無法儲存回報，請保留表單並重試。", "無法儲存回報，請保留表單並重試。", "Could not save the report. Keep the form open and retry.", "報告を保存できません。フォームを閉じずに再試行してください。") }
    static var tagCopyPalette: String { tr("复制配色到…", "複製配色到…", "複製配色到…", "Copy Colors To…", "配色のコピー先…") }
    static var tagHex: String { tr("HEX 色值", "HEX 色值", "HEX 色值", "HEX Color", "HEXカラー") }
    static var tagInvalidHex: String { tr("请输入有效的六位 HEX 色值", "請輸入有效的六位 HEX 色值", "請輸入有效的六位 HEX 色值", "Enter a valid six-digit HEX color", "6桁の有効なHEXカラーを入力してください") }
    static var tagMoveColor: String { tr("调整色段顺序", "調整色段順序", "調整色段順序", "Reorder Color", "色の順番を変更") }
    static var tagPreview: String { tr("预览", "預覽", "預覽", "Preview", "プレビュー") }
    static var qrReviewTitle: String { tr("确认二维码内容", "確認 QR Code 內容", "確認 QR Code 內容", "Review QR Content", "QRコードの内容を確認") }
    static var qrDestination: String { tr("目标域名", "目標網域", "目標網域", "Destination Host", "アクセス先ドメイン") }
    static var qrOpen: String { tr("继续打开", "繼續開啟", "繼續開啟", "Continue", "開く") }
    static var qrReviewWarning: String { tr("请核对完整网址。域名识别不能保证链接安全；非 HTTPS 链接可能不安全。", "請核對完整網址。網域識別不能保證連結安全；非 HTTPS 連結可能不安全。", "請核對完整網址。網域識別不能保證連結安全；非 HTTPS 連結可能不安全。", "Check the full URL. Recognizing a host does not guarantee safety; non-HTTPS links may be unsafe.", "URL全体を確認してください。ドメインの識別は安全性を保証しません。HTTPS以外のリンクには注意してください。") }
    static var qrFormatWarning: String { tr("内容与所选平台的常用链接格式不符，请核对。仍可按原内容保存。", "內容與所選平台的常用連結格式不符，請核對。仍可按原內容儲存。", "內容與所選平台的常用連結格式不符，請核對。仍可按原內容儲存。", "This does not match the selected platform's usual link format. Check it before saving; the original content can still be saved.", "選択したサービスの一般的なリンク形式と異なります。確認してください。元の内容のまま保存できます。") }
    static var qrDestinationWarning: String { tr("这是 HTTP 或 IP 地址链接，请确认目标是否可信。", "這是 HTTP 或 IP 位址連結，請確認目標是否可信。", "這是 HTTP 或 IP 位址連結，請確認目標是否可信。", "This link uses HTTP or an IP address. Verify the destination.", "HTTPまたはIPアドレスのリンクです。アクセス先を確認してください。") }
    static var qrOfficialImportHint: String { tr("请从对应 App 的个人二维码页面保存图片后导入；单独填写账号不会生成官方加好友链接。", "請從對應 App 的個人 QR Code 頁面儲存圖片後匯入；單獨填寫帳號不會產生官方加好友連結。", "請從對應 App 的個人 QR Code 頁面儲存圖片後匯入；單獨填寫帳號不會產生官方加好友連結。", "Import an image saved from the app's personal QR code page. An account ID alone cannot generate its official add-contact link.", "各アプリの個人QRコード画面から画像を保存して読み込んでください。アカウントIDだけでは公式の友だち追加リンクを生成できません。") }
    static var tagReport: String { tr("上报 Tag 问题", "回報 Tag 問題", "回報 Tag 問題", "Report Tag Issue", "タグの問題を報告") }
    static var tagReportReason: String { tr("问题类型", "問題類型", "問題類型", "Issue Type", "問題の種類") }
    static var tagReportName: String { tr("名称或翻译", "名稱或翻譯", "名稱或翻譯", "Name or Translation", "名前・翻訳") }
    static var tagReportColor: String { tr("配色错误", "配色錯誤", "配色錯誤", "Incorrect Colors", "配色の誤り") }
    static var tagReportDuplicate: String { tr("重复 Tag", "重複 Tag", "重複 Tag", "Duplicate Tag", "タグの重複") }
    static var tagReportOther: String { tr("其他问题", "其他問題", "其他問題", "Other Issue", "その他") }
    static var tagReportDescription: String { tr("问题描述", "問題描述", "問題描述", "Description", "問題の詳細") }
    static var tagReportContact: String { tr("联系方式（选填）", "聯絡方式（選填）", "聯絡方式（選填）", "Contact (Optional)", "連絡先（任意）") }
    static var tagReportSubmit: String { tr("提交", "提交", "送出", "Submit", "送信") }
    static var tagReportSent: String { tr("已提交", "已提交", "已送出", "Submitted", "送信済み") }
    static var tagReportTicket: String { tr("工单号", "工單編號", "工單編號", "Ticket ID", "受付番号") }
    static var tagReportFailed: String { tr("未能确认提交结果，请重试。当前内容已保留。", "未能確認提交結果，請重試。目前內容已保留。", "未能確認送出結果，請重試。目前內容已保留。", "Could not confirm submission. Your text is retained; please retry.", "送信結果を確認できませんでした。入力内容は保持されています。再試行してください。") }
    static var tagReportLimited: String { tr("提交过于频繁，请稍后重试。", "提交過於頻繁，請稍後重試。", "送出過於頻繁，請稍後重試。", "Too many submissions. Please try again later.", "送信回数が多すぎます。しばらくしてから再試行してください。") }
    static var discardChangesTitle: String { tr("放弃未保存的更改？", "放棄未儲存的變更？", "放棄未儲存的變更？", "Discard Unsaved Changes?", "未保存の変更を破棄しますか？") }
    static var discardChangesMessage: String { tr("退出后，本次编辑的内容不会保存。", "退出後，本次編輯的內容不會儲存。", "退出後，本次編輯的內容不會儲存。", "Your edits will not be saved if you leave.", "終了すると、今回の編集内容は保存されません。") }
    static var discardChanges: String { tr("放弃更改", "放棄變更", "放棄變更", "Discard Changes", "変更を破棄") }
    static var keepEditing: String { tr("继续编辑", "繼續編輯", "繼續編輯", "Keep Editing", "編集を続ける") }
    static var tagReportDiscard: String { tr("放弃本次上报？", "放棄本次回報？", "放棄本次回報？", "Discard This Report?", "報告を破棄しますか？") }

    static var tagAppearance: String { tr("标签样式", "標籤樣式", "標籤樣式", "Tag style", "タグのスタイル") }
    static var tagFilled: String { tr("实心", "實心", "實心", "Filled", "塗りつぶし") }
    static var tagWhiteBackground: String { tr("白底", "白底", "白底", "White", "白背景") }
    static var tagPairSwapSides: String { tr("交换左右位", "交換左右位", "交換左右位", "Swap left and right", "左右を入れ替える") }
    static var tagPairType: String { tr("CP / CB Tag", "CP / CB Tag", "CP / CB Tag", "CP / CB Tag", "CP / CB タグ") }
    static var tagPairSplit: String { tr("拆分 Tag", "拆分 Tag", "拆分 Tag", "Split Tag", "タグを分ける") }
    static var tagDreamCNColor: String { tr("CN 颜色", "CN 顏色", "CN 顏色", "CN Color", "CN の色") }
    static var tagDreamAddCharacter: String { tr("添加独立角色 Tag", "新增獨立角色 Tag", "新增獨立角色 Tag", "Add Separate Character Tag", "キャラクタータグを単独で追加") }
    static var tagSensitiveInput: String { tr("这个 Tag 含有不允许的内容，请修改后重试。", "這個 Tag 含有不允許的內容，請修改後重試。", "這個 Tag 含有不允許的內容，請修改後重試。", "This tag contains disallowed content. Edit it and try again.", "このタグには使用できない表現が含まれています。入力し直してください。") }
    static var tagDreamQuestion: String { tr("请问您和角色的关系是？", "請問您和角色的關係是？", "請問您和角色的關係是？", "What is your relationship with this character?", "キャラクターとの関係は？") }
    static var tagDreamRomance: String { tr("爱情向", "愛情向", "愛情向", "Romantic", "恋愛") }
    static var tagDreamPlatonic: String { tr("友情·亲情向", "友情・親情向", "友情・親情向", "Friendship or family", "友情・家族愛") }
    static var tagDreamHint: String { tr("将自定义 CN Tag 拖到库内角色 Tag 的中央，即可组成梦向 Tag。", "將自訂 CN Tag 拖到庫內角色 Tag 的中央，即可組成夢向 Tag。", "將自訂 CN Tag 拖到庫內角色 Tag 的中央，即可組成夢向 Tag。", "Drop your custom CN tag onto the center of a library character tag to create a yume tag.", "自作のCNタグをライブラリのキャラクタータグの中央に重ねると、夢タグを作れます。") }
    static var tagPairHint: String { tr("把可组合的角色 Tag 拖到另一个的中间可组成 CP / CB，拖动的角色在左。拖到边缘可调整顺序。", "把可組合的角色 Tag 拖到另一個的中央可組成 CP / CB，拖曳的角色在左。拖到邊緣可調整順序。", "把可組合的角色 Tag 拖到另一個的中央可組成 CP / CB，拖曳的角色在左。拖到邊緣可調整順序。", "Drop an eligible character tag onto the center of another to create a CP / CB tag. The dragged character goes on the left. Drop near an edge to reorder.", "組み合わせ可能なキャラクタータグを別のタグの中央に重ねると、CP / CB タグを作れます。ドラッグしたキャラが左側になります。端に重ねると並べ替えられます。") }
    static var tagPairChoice: String { tr("CP：双色实心；CB：双色描边。可在「Tag 颜色」中随时切换。", "CP：雙色實心；CB：雙色描邊。可在「Tag 顏色」中隨時切換。", "CP：雙色實心；CB：雙色描邊。可在「Tag 顏色」中隨時切換。", "CP: filled with both colors. CB: colored outline and text. Change this anytime in Tag Colors.", "CP：2色の塗りつぶし。CB：2色の枠線と文字。「Tag Colors」でいつでも変更できます。") }
    // MeQR通行码 / 我的工单
    static var myTickets: String { tr("我的工单", "我的工單", "我的工單", "My Tickets", "マイチケット") }
    static var supportCode: String { tr("MeQR通行码", "MeQR通行碼", "MeQR通行碼", "MeQR Pass Code", "MeQRパスコード") }
    static var supportCodeRotated: String { tr("MeQR通行码已更新，旧码仍可查询原工单。", "MeQR通行碼已更新，舊碼仍可查詢原工單。", "MeQR通行碼已更新，舊碼仍可查詢原工單。", "Your MeQR Pass Code was updated. The old code still opens its ticket.", "MeQRパスコードを更新しました。旧コードでも元のチケットを確認できます。") }
    static var supportCodeSavedNote: String { tr("已保存在「我的工单」，可随时查看处理进度。", "已儲存在「我的工單」，可隨時查看處理進度。", "已儲存在「我的工單」，可隨時查看處理進度。", "Saved in “My Tickets” — check progress anytime.", "「マイチケット」に保存しました。進捗はいつでも確認できます。") }
    static var ticketUpdateBanner: String { tr("你的工单有新进展", "你的工單有新進展", "你的工單有新進展", "There's an update on your ticket", "チケットに新しい進展があります") }
    static var ticketNeedsInfo: String { tr("需要补充信息", "需要補充資料", "需要補充資訊", "Info Needed", "追加情報が必要") }
    static var ticketNeedsInfoDetail: String { tr("开发团队需要你补充信息，请直接在下方提交。", "開發團隊需要你補充資料，請直接在下方提交。", "開發團隊需要你補充資訊，請直接在下方提交。", "The team needs more information. Submit it directly below.", "追加情報が必要です。下のフォームから直接送信してください。") }
    static var ticketStatus: String { tr("状态", "狀態", "狀態", "Status", "ステータス") }
    static var ticketStatusOpen: String { tr("待处理", "待處理", "待處理", "Open", "未対応") }
    static var ticketStatusProcessing: String { tr("处理中", "處理中", "處理中", "In Progress", "対応中") }
    static var ticketStatusResolved: String { tr("已解决", "已解決", "已解決", "Resolved", "解決済み") }
    static var ticketStatusClosed: String { tr("已关闭", "已關閉", "已關閉", "Closed", "クローズ") }
    static var adminReply: String { tr("开发团队回复", "開發團隊回覆", "開發團隊回覆", "Team Reply", "開発チームからの返信") }
    static var ticketNoReply: String { tr("暂无回复", "暫無回覆", "暫無回覆", "No reply yet", "返信はまだありません") }
    static var ticketListEmpty: String { tr("暂无工单", "暫無工單", "暫無工單", "No Tickets", "チケットはありません") }
    static var ticketListEmptyHint: String { tr("提交 Tag 上报后，工单和 MeQR通行码会出现在这里。", "提交 Tag 回報後，工單和 MeQR通行碼會出現在這裡。", "提交 Tag 回報後，工單和 MeQR通行碼會出現在這裡。", "Tag reports you submit will appear here with their MeQR Pass Codes.", "タグ報告を送信すると、チケットとMeQRパスコードがここに表示されます。") }
    static var ticketSubmittedAt: String { tr("提交时间", "提交時間", "提交時間", "Submitted", "送信日時") }
    static var ticketUpdatedAt: String { tr("更新时间", "更新時間", "更新時間", "Updated", "更新日時") }
    static var ticketLoadFailed: String { tr("工单加载失败，请检查网络后重试。", "工單載入失敗，請檢查網絡後重試。", "工單載入失敗，請檢查網路後重試。", "Couldn't load tickets. Check your connection and try again.", "チケットを読み込めません。接続を確認して再試行してください。") }
    static var ticketMyMessages: String { tr("我提交的补充", "我提交的補充", "我提交的補充", "My additional information", "送信した補足情報") }
    static var ticketAddInfo: String { tr("提交补充资料", "提交補充資料", "提交補充資料", "Add information", "補足情報を追加") }
    static var ticketAddInfoPlaceholder: String { tr("补充说明（2000字以内）", "補充說明（2000字以內）", "補充說明（2000字以內）", "Additional details (max 2,000 characters)", "補足説明（2000文字以内）") }
    static var ticketSend: String { tr("提交补充", "提交補充", "提交補充", "Send", "送信") }
    static var ticketMessageFailed: String { tr("补充资料提交失败，请稍后重试。", "補充資料提交失敗，請稍後重試。", "補充資料提交失敗，請稍後重試。", "Couldn't send additional information. Please try again later.", "補足情報を送信できません。後でもう一度お試しください。") }
    static var ticketAddFile: String { tr("添加照片或视频", "加入照片或影片", "加入照片或影片", "Add photo or video", "写真または動画を追加") }
    static var ticketRemoveAttachment: String { tr("移除", "移除", "移除", "Remove", "削除") }
    static var ticketAttachmentLoading: String { tr("读取附件中…", "讀取附件中…", "讀取附件中…", "Loading attachment…", "添付ファイルを読み込み中…") }
    static var ticketAttachmentTooLarge: String { tr("文件不能超过 50 MB。", "檔案不能超過 50 MB。", "檔案不能超過 50 MB。", "The file must be 50 MB or smaller.", "ファイルは50 MB以下にしてください。") }
    static var ticketAttachmentFailed: String { tr("无法读取这个照片或视频。", "無法讀取這張照片或影片。", "無法讀取這張照片或影片。", "Couldn't read that photo or video.", "写真または動画を読み込めませんでした。") }
    static var tagReportIncludeSupportCode: String { tr("同时发送 MeQR通行码", "同時傳送 MeQR通行碼", "同時傳送 MeQR通行碼", "Include MeQR Pass Code", "MeQRパスコードも送信") }
    static var tagReportIncludeSupportCodeHint: String { tr("选择“是”后会自动获取 MeQR通行码并绑定本次工单；关闭后不会发送设备标识或 MeQR通行码。", "選擇「是」後會自動取得 MeQR通行碼並綁定本次工單；關閉後不會傳送裝置識別碼或 MeQR通行碼。", "選擇「是」後會自動取得 MeQR通行碼並綁定本次工單；關閉後不會傳送裝置識別碼或 MeQR通行碼。", "When enabled, the app fetches a MeQR Pass Code and binds this ticket. When disabled, no device ID or MeQR Pass Code is sent.", "オンにするとMeQRパスコードを取得してこのチケットに紐付けます。オフの場合、デバイスIDとコードは送信しません。") }
    static var blankCodeFooter: String { tr("在官网查询工单进度时，可以手动输入这个 MeQR通行码。", "在官網查詢工單進度時，可以手動輸入這個 MeQR通行碼。", "在官網查詢工單進度時，可以手動輸入這個 MeQR通行碼。", "Enter this MeQR Pass Code on the website to look up your ticket progress.", "サイトで進捗を確認する際にこのMeQRパスコードを入力できます。") }
    static var ticketAnonymousNote: String { tr("该工单未绑定 MeQR通行码，无法在 App 内查询进展或补充资料，可凭工单编号到网页 report.meqrcode.cn/track 查询。", "該工單未綁定 MeQR通行碼，無法在 App 內查詢進展或補充資料，可憑工單編號到網頁 report.meqrcode.cn/track 查詢。", "該工單未綁定 MeQR通行碼，無法在 App 內查詢進展或補充資訊，可憑工單編號到網頁 report.meqrcode.cn/track 查詢。", "This ticket isn't linked to a MeQR Pass Code, so you can't track progress or add information in the app. Look it up with the ticket ID at report.meqrcode.cn/track.", "このチケットはMeQRパスコードに紐付いていないため、App内での進捗確認や情報の追加はできません。チケット番号を report.meqrcode.cn/track で入力してください。") }
    static var submitTicket: String { tr("提交工单", "提交工單", "提交工單", "Submit Ticket", "チケットを送信") }
    static var submitTicketHint: String { tr("提交时将自动附带最近的使用日志，用于问题排查。", "提交時將自動附上最近的使用日誌，用於問題排查。", "提交時將自動附上最近的使用紀錄，用於問題排查。", "The latest usage log is attached automatically to help diagnose the issue.", "送信時に最新の利用ログを自動で添付し、問題の調査に使用します。") }
    static var ticketFormTitle: String { tr("标题", "標題", "標題", "Title", "タイトル") }
    static var ticketFormTitlePlaceholder: String { tr("简要描述问题", "簡要描述問題", "簡要描述問題", "Briefly describe the issue", "問題を簡単に説明") }
    static var ticketFormDescription: String { tr("描述", "描述", "描述", "Description", "詳細") }
    static var ticketFormDescriptionPlaceholder: String { tr("请描述遇到的问题、操作步骤和预期结果", "請描述遇到的問題、操作步驟和預期結果", "請描述遇到的問題、操作步驟和預期結果", "Describe what happened, the steps, and what you expected.", "発生した問題、操作手順、期待する結果を入力してください") }
    static var ticketFormEvidence: String { tr("图片证据（选填）", "圖片證據（選填）", "圖片證據（選填）", "Image Evidence (Optional)", "画像の証拠（任意）") }
    static var ticketFormAddEvidence: String { tr("添加图片或视频", "加入圖片或影片", "加入圖片或影片", "Add Photos or Videos", "写真または動画を追加") }
    static var ticketFormEvidenceLimit: String { tr("最多添加 5 个文件", "最多加入 5 個檔案", "最多加入 5 個檔案", "Up to 5 files", "最大5ファイル") }
    static var ticketFormContact: String { tr("联系方式（选填）", "聯絡方式（選填）", "聯絡方式（選填）", "Contact (Optional)", "連絡先（任意）") }
    static var ticketAttachLog: String { tr("附带使用日志", "附帶使用日誌", "附帶使用紀錄", "Attach Usage Log", "利用ログを添付") }
    static var ticketAttachCode: String { tr("附带 MeQR通行码", "附帶 MeQR通行碼", "附帶 MeQR通行碼", "Attach MeQR Pass Code", "MeQRパスコードを添付") }
    static var ticketAttachFooter: String { tr("日志为最近的操作记录，MeQR通行码便于我们后续与你跟进；均由你手动选择是否上传。", "日誌為最近的操作記錄，MeQR通行碼便於我們後續與你跟進；均由你手動選擇是否上傳。", "日誌為最近的操作記錄，MeQR通行碼便於我們後續與你跟進；均由你手動選擇是否上傳。", "The log contains recent app activity and the MeQR Pass Code lets us follow up with you — both are uploaded only if you opt in.", "ログは最近の操作記録、MeQRパスコードはフォローアップ用です。どちらも任意でアップロードを選択できます。") }
    static var ticketFormContactPlaceholder: String { tr("邮箱或其他联系方式", "電郵或其他聯絡方式", "電子郵件或其他聯絡方式", "Email or other contact", "メールなど") }
    static var ticketFormLimits: String { tr("标题最多 80 字，描述最多 5000 字。", "標題最多 80 字，描述最多 5000 字。", "標題最多 80 字，描述最多 5000 字。", "Title: 80 characters max. Description: 5,000 characters max.", "タイトルは80文字、詳細は5000文字までです。") }
    static var ticketFormSubmitting: String { tr("正在提交…", "正在提交…", "正在送出…", "Submitting…", "送信中…") }
    static var ticketFormSuccess: String { tr("工单已提交", "工單已提交", "工單已送出", "Ticket Submitted", "チケットを送信しました") }
    static var ticketFormSuccessHint: String { tr("我们会在「我的工单」中更新处理进度。", "我們會在「我的工單」中更新處理進度。", "我們會在「我的工單」中更新處理進度。", "We'll update progress in My Tickets.", "「マイチケット」で進捗を更新します。") }
    static var ticketFormFailed: String { tr("提交失败，请检查网络后重试。当前内容已保留。", "提交失敗，請檢查網絡後重試。目前內容已保留。", "提交失敗，請檢查網路後重試。目前內容已保留。", "Couldn't submit. Check your connection and retry; your draft is kept.", "送信できませんでした。接続を確認して再試行してください。入力内容は保持されています。") }
    static func tr(_ zhHans: String, _ zhHantHK: String, _ zhHantTW: String, _ en: String, _ ja: String) -> String {
        switch AppSettings.shared.resolvedLanguage {
        case .system, .en:
            return en
        case .zhHans:
            return zhHans
        case .zhHantHK:
            return zhHantHK
        case .zhHantTW:
            return zhHantTW
        case .ja:
            return ja
        }
    }

    static func tr(_ zh: String, _ en: String) -> String {
        tr(zh, zh, zh, en, en)
    }

    // MainView
    static var qrID: String { "喜劳转扩" }
    static var noQRCodesYet: String { tr("还没有二维码", "還沒有 QR Code", "還沒有 QR Code", "No QR Codes Yet", "QRコードがまだありません") }
    static var addFirstQR: String { tr("添加你的第一个社交二维码，开始使用", "加入你的第一個社交 QR Code，開始使用", "加入你的第一個社群 QR Code，開始使用", "Add your first social QR code to get started.", "最初のSNS用QRコードを追加して始めましょう。") }
    static var deleteConfirm: String { tr("确定要删除", "確定要刪除", "確定要刪除", "Are you sure you want to delete", "削除しますか") }
    static func deleteConfirm(_ name: String) -> String { tr("确定要删除 \"\(name)\" 吗？", "確定要刪除 \"\(name)\" 嗎？", "確定要刪除 \"\(name)\" 嗎？", "Are you sure you want to delete \"\(name)\"?", "\"\(name)\"を削除しますか？") }
    static var cancel: String { tr("取消", "取消", "取消", "Cancel", "キャンセル") }
    static var delete: String { tr("删除", "刪除", "刪除", "Delete", "削除") }
    static var done: String { tr("完成", "完成", "完成", "Done", "完了") }
    static var ok: String { tr("好", "好", "好", "OK", "OK") }
    static var moreSettings: String { tr("更多设置", "更多設定", "更多設定", "More Settings", "その他の設定") }
    static var meqrProfileCode: String { tr("MeQR 交换码", "MeQR 交換碼", "MeQR 交換碼", "MeQR Profile Code", "MeQR 交換コード") }
    static var scanMeQRCode: String { tr("扫 MeQR 交换码", "掃 MeQR 交換碼", "掃描 MeQR 交換碼", "Scan MeQR Code", "MeQRコードをスキャン") }
    static var encounters: String { tr("认识记录", "認識記錄", "認識紀錄", "Encounters", "出会った人") }
    static var events: String { tr("线下活动", "線下活動", "線下活動", "Events", "イベント") }

    // Add/Edit Profile
    static var qrSource: String { tr("二维码来源", "QR Code 來源", "QR Code 來源", "QR Source", "QRコードの入力元") }
    static var generateFromText: String { tr("从文本生成", "由文字生成", "從文字產生", "Generate from Text", "テキストから生成") }
    static var importQRImage: String { tr("导入二维码图片", "匯入 QR Code 圖片", "匯入 QR Code 圖片", "Import QR Image", "QR画像を読み込む") }
    static var selectQRImage: String { tr("选择二维码图片", "選擇 QR Code 圖片", "選擇 QR Code 圖片", "Select QR Image", "QR画像を選択") }
    static var changeQRImage: String { tr("更换二维码图片", "更換 QR Code 圖片", "更換 QR Code 圖片", "Change QR Image", "QR画像を変更") }
    static var urlOrText: String { tr("URL 或文本", "URL 或文字", "URL 或文字", "URL or text to encode", "URLまたはテキスト") }
    static var chooseAvatar: String { tr("选择头像", "選擇頭像", "選擇頭像", "Choose Avatar", "アイコンを選択") }
    static var changeAvatar: String { tr("更换头像", "更換頭像", "更換頭像", "Change Avatar", "アイコンを変更") }
    static var replaceFromQRImage: String { tr("从二维码图片替换", "由 QR Code 圖片替換", "從 QR Code 圖片替換", "Replace from QR Image", "QR画像から置き換え") }
    static var details: String { tr("详情", "詳情", "詳細資料", "Details", "詳細") }
    static var subtitleInfo: String { tr("副标题 / 信息（可选）", "副標題 / 資料（可選）", "副標題 / 資訊（選填）", "Subtitle / Info (optional)", "サブタイトル / 情報（任意）") }
    static var platform: String { tr("平台", "平台", "平台", "Platform", "プラットフォーム") }
    static var commonPlatforms: String { tr("常用软件", "常用軟件", "常用 App", "Common Apps", "よく使うアプリ") }
    static var socialPlatforms: String { tr("社交", "社交", "社群", "Social", "ソーシャル") }
    static var professionalPlatforms: String { tr("职业", "職業", "職業", "Professional", "仕事") }
    static var appearance: String { tr("外观", "外觀", "外觀", "Appearance", "外観") }
    static var textColor: String { tr("文字颜色", "文字顏色", "文字顏色", "Text Color", "文字色") }
    static var qrCodeColor: String { tr("二维码颜色", "QR Code 顏色", "QR Code 顏色", "QR Code Color", "QRコードの色") }
    static var backgroundColor: String { tr("背景颜色", "背景顏色", "背景顏色", "Background Color", "背景色") }
    static var cornerRadius: String { tr("圆角", "圓角", "圓角", "Corner Radius", "角丸") }
    static var preview: String { tr("预览", "預覽", "預覽", "Preview", "プレビュー") }
    static var save: String { tr("保存", "儲存", "儲存", "Save", "保存") }
    static var cardTemplate: String { tr("卡片模板", "卡片模板", "卡片模板", "Card Template", "カードテンプレート") }
    static var templateStandard: String { tr("标准", "標準", "標準", "Standard", "標準") }
    static var templateConventionPass: String { tr("漫展通行证", "漫展通行證", "漫展通行證", "Convention Pass", "イベントパス") }
    static var templateRhodesPass: String { tr("明日方舟通行证", "明日方舟通行證", "明日方舟通行證", "Arknights Pass", "アークナイツパス") }
    static var passLabel: String { tr("通行证", "通行證", "通行證", "Pass", "パス") }
    static var userInfoLabel: String { tr("用户信息", "使用者資訊", "使用者資訊", "User Info", "ユーザー情報") }
    static var passSubtitleLabel: String { tr("通行证短标签", "通行證短標籤", "通行證短標籤", "Pass Short Label", "パス短いラベル") }
    static var passSubtitleHint: String { tr("显示在名字下面，最多 10 个汉字。", "顯示在名字下面，最多 10 個漢字。", "顯示在名字下面，最多 10 個漢字。", "Shown under the name. Up to 10 CJK characters.", "名前の下に表示します。漢字10文字まで。") }
    static var templateHint: String { tr("模板会改变名片排版；颜色、头像、背景图仍然可以自己调。", "模板會改變名片排版；顏色、頭像、背景圖仍然可以自己調。", "模板會改變名片排版；顏色、頭像、背景圖仍然可以自己調。", "Templates change the card layout. Colors, avatar, and background remain editable.", "テンプレートはレイアウトを変更します。色、アイコン、背景は編集できます。") }
    static var passBannerImage: String { tr("横版头图", "橫版頭圖", "橫版頭圖", "Landscape Header Image", "横長ヘッダー画像") }
    static var changePassBannerImage: String { tr("更换横版头图", "更換橫版頭圖", "更換橫版頭圖", "Change Landscape Header", "横長ヘッダーを変更") }
    static var passBannerHint: String { tr("通行证可以单独选择一张横版头图做卡片 banner；背景图仍然可以用竖版图。", "通行證可以單獨選擇一張橫版頭圖做卡片 banner；背景圖仍然可以用豎版圖。", "通行證可以單獨選擇一張橫版頭圖做卡片 banner；背景圖仍然可以用直式圖。", "Pass can use a separate landscape header while the main background stays portrait.", "パスでは横長ヘッダー画像を別に選べます。背景は縦長のままで使えます。") }
    static var removePassBanner: String { tr("移除横版头图", "移除橫版頭圖", "移除橫版頭圖", "Remove Landscape Header", "横長ヘッダーを削除") }

    // Crop View
    static var choose: String { tr("选择", "選擇", "選擇", "Choose", "選択") }
    static var couldNotDecodeQR: String { tr("无法识别二维码", "無法識別 QR Code", "無法辨識 QR Code", "Could Not Decode QR", "QRコードを読み取れません") }
    static var noQRFound: String { tr("图片中没有找到二维码", "圖片中找不到 QR Code", "圖片中找不到 QR Code", "No QR code found in this image.", "画像内にQRコードが見つかりません。") }
    static var decodingQR: String { tr("正在识别二维码...", "正在識別 QR Code...", "正在辨識 QR Code...", "Decoding QR...", "QRコードを読み取り中...") }

    // Language
    static var languageSelection: String { tr("语言选择", "語言選擇", "語言選擇", "Language", "言語選択") }
    static var followSystem: String { tr("跟随系统", "跟隨系統", "跟隨系統", "Follow System", "システムに合わせる") }
    static var themeLight: String { tr("浅色", "淺色", "淺色", "Light", "ライト") }
    static var themeDark: String { tr("深色", "深色", "深色", "Dark", "ダーク") }
    static var languageRestartNotice: String { tr("部分新语言内容可能需要重启软件才能生效", "部分新語言內容可能需要重新啟動軟件才能生效", "部分新語言內容可能需要重新啟動軟體才能生效", "Some new language resources may require restarting the app to take effect.", "一部の新しい言語リソースは、アプリの再起動後に反映される場合があります。") }

    // Cluster
    static var newCluster: String { tr("新建卡片", "新增卡片", "新增卡片", "New Card", "新規カード") }
    static var addToExistingCluster: String { tr("添加到现有卡片", "加入至現有卡片", "新增到現有卡片", "Add to Existing Card", "既存のカードに追加") }
    static var editCluster: String { tr("编辑卡片", "編輯卡片", "編輯卡片", "Edit Card", "カードを編集") }
    static var deleteCluster: String { tr("删除卡片", "刪除卡片", "刪除卡片", "Delete Card", "カードを削除") }
    static var deleteClusterConfirm: String { tr("确定要删除整张卡片及其所有二维码？", "確定要刪除整張卡片及其中所有 QR Code？", "確定要刪除整張卡片和裡面的所有 QR Code？", "Delete this card and all its QR codes?", "このカードとすべてのQRコードを削除しますか？") }
    static var deleteQRFromCluster: String { tr("删除这个二维码", "刪除這個 QR Code", "刪除這個 QR Code", "Delete This QR Code", "このQRコードを削除") }
    static var addQRToCluster: String { tr("添加二维码", "加入 QR Code", "新增 QR Code", "Add QR Code", "QRコードを追加") }
    static var clusterInfo: String { tr("卡片信息", "卡片資料", "卡片資訊", "Card Info", "カード情報") }
    static var clusterName: String { tr("卡片名称", "卡片名稱", "卡片名稱", "Card Name", "カード名") }
    static var sharedFieldsNote: String { tr("这些信息由卡片共享，想改的话去卡片设置", "這些資料由卡片共用，想改的話去卡片設定", "這些資訊由卡片共用，想改的話去卡片設定", "Shared by card. Edit in card settings.", "以下はカードで共有されます。編集はカード設定から行ってください。") }
    static var qrCodesInCluster: String { tr("卡片中的二维码", "卡片中的 QR Code", "卡片中的 QR Code", "QR Codes", "QRコード") }
    static var noClustersYet: String { tr("还没有卡片", "還沒有卡片", "還沒有卡片", "No Cards Yet", "カードがまだありません") }
    static var selectCluster: String { tr("选择卡片", "選擇卡片", "選擇卡片", "Select Card", "カードを選択") }
    static var editQRInCluster: String { tr("编辑二维码", "編輯 QR Code", "編輯 QR Code", "Edit QR Code", "QRコードを編集") }
    static var singleQRCode: String { tr("单个二维码", "單個 QR Code", "單個 QR Code", "Single QR Code", "単体QRコード") }

    // Background Image
    static var backgroundImage: String { tr("背景图片", "背景圖片", "背景圖片", "Background Image", "背景画像") }
    static var useCustomImage: String { tr("使用自定义图片", "使用自訂圖片", "使用自訂圖片", "Use Custom Image", "カスタム画像を使う") }
    static var removeBackgroundImage: String { tr("移除背景图片", "移除背景圖片", "移除背景圖片", "Remove Background Image", "背景画像を削除") }
    static var cardOpacity: String { tr("卡片不透明度", "卡片不透明度", "卡片不透明度", "Card Opacity", "カードの不透明度") }
    static var cardGlassStrength: String { tr("磨砂强度", "磨砂強度", "磨砂強度", "Frosting Strength", "すりガラスの強さ") }
    static var cardGlassEffect: String { tr("毛玻璃效果", "毛玻璃效果", "毛玻璃效果", "Frosted Glass", "すりガラス効果") }
    static var customPlatformName: String { tr("平台名称", "平台名稱", "平台名稱", "Platform Name", "プラットフォーム名") }
    static var reorderClusters: String { tr("排序卡片", "排序卡片", "排序卡片", "Reorder Cards", "カードを並べ替え") }
    static var aboutSoftware: String { tr("关于软件", "關於軟件", "關於 App", "About", "このアプリについて") }
    static var privacyPolicy: String { tr("隐私政策", "私隱政策", "隱私權政策", "Privacy Policy (English)", "プライバシーポリシー（英語）") }
    static var icpFiling: String { tr("备案信息", "備案資訊", "備案資訊", "ICP Filing", "ICP备案") }
    static var contactDeveloper: String { tr("联系开发者", "聯絡開發者", "聯絡開發者", "Contact Developer", "開発者に連絡") }
    // 扩列图生成器
    static var shareCardGuide: String { tr("点头像换图 · 点文字修改 · 拖贴纸摆位置", "點頭像換圖 · 點文字修改 · 拖貼紙擺位置", "點頭像換圖 · 點文字修改 · 拖貼紙擺位置", "Tap avatar to change · Tap text to edit · Drag stickers to place", "アイコンで画像変更 · 文字をタップして編集 · ステッカーをドラッグ") }
    static var shareCardAddName: String { tr("＋ 添加名称", "＋ 加入名稱", "＋ 加入名稱", "＋ Add name", "＋ 名前を追加") }
    static var shareCardAddBio: String { tr("＋ 添加简介", "＋ 加入簡介", "＋ 加入簡介", "＋ Add bio", "＋ 自己紹介を追加") }
    static var shareCardFramingHelp: String { tr("调整取景：在预览背景上拖动移动，双指缩放", "調整取景：在預覽背景上拖動移動，雙指縮放", "調整取景：在預覽背景上拖曳移動，雙指縮放", "Adjust framing: drag the preview background to move; pinch to zoom", "背景の構図調整：プレビューの背景をドラッグして移動、ピンチで拡大縮小") }
    static var shareCardFramingHint: String { tr("调整取景 · 拖动移动 · 双指缩放", "調整取景 · 拖動移動 · 雙指縮放", "調整取景 · 拖曳移動 · 雙指縮放", "Framing · Drag to move · Pinch to zoom", "構図調整 · ドラッグで移動 · ピンチで拡大縮小") }
    static var shareCardSaving: String { tr("正在保存…", "正在儲存…", "正在儲存…", "Saving…", "保存中…") }
    static var shareCardReading: String { tr("正在读取图片…", "正在讀取圖片…", "正在讀取圖片…", "Reading image…", "画像を読み込み中…") }
    static var shareCardReadFailed: String { tr("这张图暂时读不了，请重试或换一张", "這張圖暫時讀不了，請重試或換一張", "這張圖暫時無法讀取，請重試或換一張", "This image could not be read. Retry or choose another image.", "画像を読み込めません。再試行するか別の画像を選んでください。") }
    static var shareCardRetry: String { tr("重试", "重試", "重試", "Retry", "再試行") }
    static var shareCardOpenSettings: String { tr("去设置", "前往設定", "前往設定", "Open Settings", "設定を開く") }
    static var shareCardLater: String { tr("稍后", "稍後", "稍後", "Later", "後で") }
    static var shareCardPermissionRecovery: String { tr("允许添加照片后，就能保存扩列图", "允許加入照片後，就能儲存擴列圖", "允許加入照片後，就能儲存擴列圖", "Allow adding photos in Settings to save your share card.", "設定で写真の追加を許可すると、拡列カードを保存できます。") }
    static var shareCardQRMissing: String { tr("还没有可用的二维码，请先添加内容或更换平台", "還沒有可用的 QR Code，請先加入內容或更換平台", "還沒有可用的 QR Code，請先加入內容或更換平台", "No QR code available. Add content or change platform.", "QRコードがありません。内容を追加するかプラットフォームを変更してください。") }
    static var shareCardQRFailed: String { tr("二维码生成失败，请更换平台或检查内容后重试", "QR Code 產生失敗，請更換平台或檢查內容後重試", "QR Code 產生失敗，請更換平台或檢查內容後重試", "QR generation failed. Change platform or check the content and retry.", "QRコードを生成できません。プラットフォームを変更するか内容を確認してください。") }
    static var shareCardOccluded: String { tr("人物挡住二维码了，仍要保存吗？", "人物擋住 QR Code 了，仍要儲存嗎？", "人物擋住 QR Code 了，仍要儲存嗎？", "A character overlaps the QR code. Save anyway?", "キャラクターがQRコードに重なっています。保存しますか？") }
    static var shareCardContinue: String { tr("继续", "繼續", "繼續", "Continue", "続ける") }
    static var shareCardReturnToAdjust: String { tr("返回调整", "返回調整", "返回調整", "Back to editing", "調整に戻る") }
    static var shareCardAvatarRestored: String { tr("已恢复原头像 ·", "已恢復原頭像 ·", "已恢復原頭像 ·", "Original avatar restored ·", "元のアイコンに戻しました ·") }
    static var shareCardUndo: String { tr("撤销", "復原", "復原", "Undo", "取り消す") }
    static var shareCardAvatar: String { tr("头像", "頭像", "頭像", "Avatar", "アイコン") }
    static var shareCardAvatarChange: String { tr("更换头像", "更換頭像", "更換頭像", "Change Avatar", "アイコンを変更") }
    static var shareCardAvatarReset: String { tr("恢复默认头像", "恢復默認頭像", "恢復預設頭像", "Reset Avatar", "デフォルトに戻す") }
    static var sharePickFromLibrary: String { tr("从相册选择", "從相簿選擇", "從相簿選擇", "Choose from Library", "ライブラリから選択") }
    static var shareZoneAvatar: String { tr("头像", "頭像", "頭像", "Avatar", "アイコン") }
    static var shareZoneName: String { tr("名称", "名稱", "名稱", "Name", "名前") }
    static var shareZoneBio: String { tr("简介", "簡介", "簡介", "Bio", "紹介") }
    static var shareCardConfirmManual: String { tr("手动确认", "手動確認", "手動確認", "Confirm", "手動で確認") }
    static var shareCardBlockTitle: String { tr("你的QQ人摆放位置可能会导致内容被遮挡哦", "你的QQ人擺放位置可能會導致內容被遮擋哦", "你的QQ人擺放位置可能會導致內容被遮擋哦", "Your sticker placement may cover some content.", "QQ人の配置によりコンテンツが隠れる可能性があります。") }
    static var shareCardBlockKeep: String { tr("我觉得没问题", "我覺得沒問題", "我覺得沒問題", "It's fine", "問題ありません") }
    static var shareCardBlockRestore: String { tr("还是返回之前的位置吧", "還是返回之前的位置吧", "還是返回之前的位置吧", "Move it back", "元の位置に戻す") }
    static var shareCardBackground: String { tr("背景", "背景", "背景", "Background", "背景") }
    static var shareCardBgGradient: String { tr("主题渐变", "主題漸層", "主題漸層", "Gradient", "グラデーション") }
    static var shareCardBgCardImage: String { tr("卡片背景图", "卡片背景圖", "卡片背景圖", "Card Image", "カード背景") }
    static var shareCardBgCustom: String { tr("自定义图片", "自訂圖片", "自訂圖片", "Custom", "カスタム") }
    static var shareCardDecorations: String { tr("装饰", "裝飾", "裝飾", "Decorations", "デコレーション") }
    static var shareCardDecorationSize: String { tr("大小", "大小", "大小", "Size", "サイズ") }
    static var shareCardDecorationRotation: String { tr("旋转", "旋轉", "旋轉", "Rotation", "回転") }
    static var shareCardPanelStyle: String { tr("卡面样式", "卡面樣式", "卡面樣式", "Panel Style", "パネルスタイル") }
    static var shareCardPanelSolid: String { tr("纯白卡面", "純白卡面", "純白卡面", "Solid", "単色") }
    static var shareCardPanelOpacity: String { tr("卡面浓度", "卡面濃度", "卡面濃度", "Panel Intensity", "カードの濃度") }
    static var shareCardPanelGlass: String { tr("毛玻璃", "毛玻璃", "毛玻璃", "Frosted", "すりガラス") }

    static var shareCardShowDecoration: String { tr("在这张扩列图上显示", "在這張擴列圖上顯示", "在這張擴列圖上顯示", "Show on this share card", "この拡列カードに表示") }

    static var shareCardShowPlatformName: String { tr("显示平台名", "顯示平台名", "顯示平台名稱", "Show Platform Name", "プラットフォーム名を表示") }

    static var shareCardGenerate: String { tr("生成扩列图", "生成擴列圖", "生成擴列圖", "Create Share Card", "拡列カードを作成") }
    static var shareCardTitle: String { tr("扩列图", "擴列圖", "擴列圖", "Share Card", "拡列カード") }
    static var shareCardAdjust: String { tr("调整", "調整", "調整", "Adjust", "調整") }
    static var shareCardAspect: String { tr("画幅", "畫幅", "畫幅", "Aspect Ratio", "アスペクト比") }
    static var shareCardPortrait: String { tr("竖版", "豎版", "直式", "Portrait", "縦") }
    static var shareCardLandscape: String { tr("横版", "橫版", "橫式", "Landscape", "横") }
    static var shareCardPlatform: String { tr("二维码平台", "QR Code 平台", "QR Code 平台", "QR Platform", "QRコードのプラットフォーム") }
    static var shareCardShowTags: String { tr("显示 Tag", "顯示 Tag", "顯示 Tag", "Show Tags", "タグを表示") }
    static var shareCardDecorationUnsafe: String { tr("您的QQ人摆放位置可能会导致部分内容不可读，建议您手动确认或者返回之前的位置", "您的QQ人擺放位置可能會導致部分內容不可讀，建議您手動確認或者返回之前的位置", "您的QQ人擺放位置可能會導致部分內容不可讀，建議您手動確認或者返回之前的位置", "Your sticker placement may make some content unreadable. Confirm manually or return to the previous position.", "QQ人の配置により一部の内容が読めなくなる可能性があります。手動で確認するか、元の位置に戻してください。") }
    static var shareCardReturnPrevPosition: String { tr("返回之前的位置", "返回之前的位置", "返回之前的位置", "Return to previous position", "元の位置に戻す") }
    static var shareCardSave: String { tr("保存到相册", "儲存到相簿", "儲存到照片", "Save to Photos", "写真に保存") }
    static var shareCardDecorationsHint: String { tr("拖动移动 · 双指缩放和旋转", "拖動移動 · 雙指縮放和旋轉", "拖曳移動 · 雙指縮放和旋轉", "Drag to move · Pinch and rotate with two fingers", "ドラッグで移動 · 2本指で拡大縮小・回転") }

    static var savedToPhotos: String { tr("已保存到相册", "已儲存到相簿", "已儲存到照片", "Saved to Photos", "写真に保存しました") }
    static var saveMeQRCode: String { tr("保存交换码到相册", "儲存交換碼到相簿", "儲存交換碼到照片", "Save Code to Photos", "交換コードを写真に保存") }
    static var meqrCodeHint: String { tr("对方用 MeQR 扫这个码，就能看到你的这张扩列卡并保存为认识记录。", "對方用 MeQR 掃這個碼，就能看到你的這張擴列卡並儲存為認識記錄。", "對方用 MeQR 掃描這個碼，就能看到你的這張擴列卡並儲存為認識紀錄。", "Someone can scan this with MeQR to save your profile as an encounter.", "相手がMeQRでこのコードを読み取ると、あなたのプロフィールを記録できます。") }
    static var meqrCodeSettings: String { tr("交换码设置", "交換碼設定", "交換碼設定", "Code Settings", "交換コード設定") }
    static var meqrCodeUploading: String { tr("交换码已保存，可离线扫描；正在同步在线资料…", "交換碼已儲存，可離線掃描；正在同步線上資料…", "交換碼已儲存，可離線掃描；正在同步線上資料…", "Code saved and available offline. Syncing online details…", "コードを保存しました。オフラインで読み取れます。オンライン情報を同期中…") }
    static var meqrCodeOnlineReady: String { tr("交换码已保存，在线与离线使用同一码。", "交換碼已儲存，線上與離線使用同一碼。", "交換碼已儲存，線上與離線使用同一碼。", "Code saved. The same code works online and offline.", "保存済みの同じコードをオンラインでもオフラインでも使えます。") }
    static func meqrCodeUploadFailed(_ reason: String) -> String { tr("交换码已保存，离线可用；在线资料暂未同步，下次打开会重试。", "交換碼已儲存，離線可用；線上資料暫未同步，下次開啟會重試。", "交換碼已儲存，離線可用；線上資料暫未同步，下次開啟會重試。", "Code saved and available offline. Online sync will retry next time you open it.", "コードは保存済みでオフラインでも使えます。次に開くとオンライン同期を再試行します。") }
    static var meqrCodeStillPreparing: String { tr("交换码还在生成，等它一下。", "交換碼還在產生，等它一下。", "交換碼還在產生，等它一下。", "The code is still being prepared.", "交換コードを準備中です。") }
    static var exchangeCardIntroHint: String { tr("显示在交换码页面和名片里，最多 25 个汉字；英文数字按半个汉字算。", "顯示在交換碼頁面和名片裡，最多 25 個漢字；英文數字按半個漢字算。", "顯示在交換碼頁面和名片裡，最多 25 個漢字；英文數字按半個漢字算。", "Shown on the exchange page and profile card. Up to 25 CJK characters; Latin letters count as half.", "交換コード画面とプロフィールに表示します。漢字25文字まで、英数字は半分換算。") }
    static var includedPlatforms: String { tr("塞进交换码的平台", "放入交換碼的平台", "放進交換碼的平台", "Included Platforms", "交換コードに入れるプラットフォーム") }
    static var offlineFallbackPlatform: String { tr("离线备用平台", "離線備用平台", "離線備用平台", "Offline Backup Platform", "オフライン予備プラットフォーム") }
    static var offlineFallbackPlatformHint: String { tr("没网的时候只保留这个平台，加上昵称和 25 个字以内的介绍。", "無網時只保留這個平台，加上暱稱和 25 字以內的介紹。", "沒網時只保留這個平台，加上暱稱和 25 字以內的介紹。", "When offline, MeQR keeps only this platform plus your name and a short intro.", "オフライン時は、このプラットフォームと名前、短い紹介だけを残します。") }
    static var chooseUpToThreePlatforms: String { tr("最多塞 3 个平台，不然这个码会胖到扫不动。", "最多放 3 個平台，不然這個碼會太胖不好掃。", "最多放 3 個平台，不然這個碼會太胖不好掃。", "Pick up to 3 platforms so the code stays scannable.", "読み取りやすくするため、最大3個まで選べます。") }
    static func meqrIncludedPlatforms(_ count: Int, _ names: String) -> String {
        if names.isEmpty {
            return tr("当前没有可交换的平台", "目前沒有可交換的平台", "目前沒有可交換的平台", "No platforms are included yet.", "共有できるプラットフォームがまだありません。")
        }
        return tr(
            "当前交换 \(count) 个：\(names)",
            "目前交換 \(count) 個：\(names)",
            "目前交換 \(count) 個：\(names)",
            "Sharing \(count): \(names)",
            "\(count)個を共有：\(names)"
        )
    }
    static var importMeQRFromPhoto: String { tr("从相册导入", "從相簿匯入", "從照片匯入", "Import from Photos", "写真から読み込む") }
    static var myExchangeCode: String { tr("我的交换码", "我的交換碼", "我的交換碼", "My Exchange Code", "交換コード") }
    static var wechatNotInstalled: String { tr("未安装微信，无法打开扫一扫", "未安裝微信，無法打開掃一掃", "未安裝微信，無法開啟掃一掃", "WeChat is not installed.", "WeChatがインストールされていません。") }
    static var meqrProfileFound: String { tr("发现 MeQR 名片", "發現 MeQR 名片", "發現 MeQR 名片", "MeQR Profile Found", "MeQRプロフィールを検出") }
    static var saveEncounter: String { tr("保存记录", "儲存記錄", "儲存紀錄", "Save Encounter", "記録を保存") }
    static var qrAppOpenFailed: String { tr("无法打开对应 App，请确认已安装并重试。", "無法開啟對應 App，請確認已安裝並重試。", "無法開啟對應 App，請確認已安裝並重試。", "Unable to open the app. Check that it is installed and try again.", "アプリを開けません。インストール済みか確認して再試行してください。") }
    static var saved: String { tr("已保存", "已儲存", "已儲存", "Saved", "保存済み") }
    static var platformsFromMeQR: String { tr("交换的平台", "交換的平台", "交換的平台", "Shared Platforms", "共有されたプラットフォーム") }
    static var noActiveEvent: String { tr("不绑定活动", "不綁定活動", "不綁定活動", "No Active Event", "イベントなし") }
    static var noActiveEventHint: String { tr("扫码保存时只记录时间，不归到具体展子。", "掃碼儲存時只記錄時間，不歸到具體展子。", "掃描儲存時只記錄時間，不歸到具體活動。", "New scans will not be attached to an event.", "新しい記録をイベントに紐づけません。") }
    static var chooseEventForEncounter: String { tr("选择展会后，新的认识记录会自动归档到这里。", "選擇展會後，新的認識記錄會自動歸檔到這裡。", "選擇活動後，新的認識紀錄會自動歸檔到這裡。", "Choose an event to file new encounters there.", "イベントを選ぶと新しい記録をそこに保存します。") }
    static var eventName: String { tr("活动名称", "活動名稱", "活動名稱", "Event Name", "イベント名") }
    static var eventVenue: String { tr("地点", "地點", "地點", "Venue", "会場") }
    static var eventAddress: String { tr("地址", "地址", "地址", "Address", "住所") }
    static var eventDate: String { tr("时间", "時間", "時間", "Date", "日時") }
    static var eventDetails: String { tr("活动信息", "活動資訊", "活動資訊", "Details", "詳細") }
    static var eventInfo: String { tr("活动信息", "活動資訊", "活動資訊", "Event Info", "イベント情報") }
    static var customEvent: String { tr("自定义活动", "自訂活動", "自訂活動", "Custom Event", "カスタムイベント") }
    static var loadingEvents: String { tr("正在拉取服务器上的近期展会...", "正在拉取伺服器上的近期展會...", "正在拉取伺服器上的近期活動...", "Loading recent events from the server...", "サーバーから最近のイベントを読み込み中...") }
    static var eventsFooter: String { tr("服务器列表可以人工维护；Only 展或小聚会可以用右上角加号手动添加。", "伺服器列表可以人工維護；Only 展或小聚會可以用右上角加號手動加入。", "伺服器列表可以人工維護；Only 場或小聚會可以用右上角加號手動新增。", "Server events can be curated manually. Use plus for small custom events.", "サーバー側のイベント一覧を手動管理できます。小規模イベントは追加できます。") }
    static var appleMaps: String { tr("Apple 地图", "Apple 地圖", "Apple 地圖", "Apple Maps", "Appleマップ") }
    static var amap: String { tr("高德", "高德", "高德", "Amap", "高德") }
    static var noEncountersYet: String { tr("还没有认识记录", "還沒有認識記錄", "還沒有認識紀錄", "No Encounters Yet", "記録はまだありません") }
    static var noEncountersHint: String { tr("扫对方的 MeQR 交换码之后，会出现在这里。", "掃對方的 MeQR 交換碼之後，會出現在這裡。", "掃描對方的 MeQR 交換碼之後，會出現在這裡。", "People you save from MeQR codes will appear here.", "MeQRコードから保存した人がここに表示されます。") }
    static var searchEncounters: String { tr("搜索昵称、备注、标签", "搜尋暱稱、備註、標籤", "搜尋暱稱、備註、標籤", "Search names, notes, tags", "名前、メモ、タグを検索") }
    static var noSearchResults: String { tr("没有搜索结果", "沒有搜尋結果", "沒有搜尋結果", "No Results", "結果がありません") }
    static var tryAnotherSearch: String { tr("换个关键词试试。", "換個關鍵字試試。", "換個關鍵字試試。", "Try another search.", "別のキーワードを試してください。") }
    static func encounterWaitingForPeer(_ count: Int) -> String { tr("等待对方确认的认识记录：\(count)", "等待對方確認的認識記錄：\(count)", "等待對方確認的認識紀錄：\(count)", "Waiting for peer confirmation: \(count)", "相手の確認待ち：\(count)") }
    static func encounterConfirmationsPending(_ count: Int) -> String { tr("交换确认待发送：\(count)", "交換確認待傳送：\(count)", "交換確認待傳送：\(count)", "Exchange confirmations pending: \(count)", "交換確認の送信待ち：\(count)") }
    static var encounterLocalOnly: String { tr("仅保存到本机，无法向对方回传资料。", "僅儲存到本機，無法向對方回傳資料。", "僅儲存到本機，無法向對方回傳資料。", "Saved on this device only; your profile cannot be sent back.", "この端末にのみ保存され、相手にプロフィールは送信されません。") }
    static var encounterSaveFailed: String { tr("认识记录无法保存，请检查储存空间后重试。", "認識記錄無法儲存，請檢查儲存空間後重試。", "認識紀錄無法儲存，請檢查儲存空間後重試。", "Could not save the encounter. Check available storage and try again.", "記録を保存できません。空き容量を確認して再試行してください。") }
    static var encounterInfo: String { tr("记录信息", "記錄資料", "紀錄資訊", "Encounter Info", "記録情報") }
    static var metAt: String { tr("认识时间", "認識時間", "認識時間", "Met At", "会った日時") }
    static var note: String { tr("备注", "備註", "備註", "Note", "メモ") }
    static var tags: String { tr("标签", "標籤", "標籤", "Tags", "タグ") }
    static var tagLimitReached: String { tr("最多添加 15 个 Tag", "最多加入 15 個 Tag", "最多新增 15 個 Tag", "Up to 15 tags", "Tagは最大15個です") }
    static var tagInputHint: String { tr("搜索或自定义 tag，或从右侧列表选择 →", "搜尋或自訂 tag，或從右側清單選擇 →", "搜尋或自訂 tag，或從右側清單選擇 →", "Search or create a tag, or choose from the list →", "タグを検索・作成、または右の一覧から選択 →") }
    static var tagColors: String { tr("标签颜色", "標籤顏色", "標籤顏色", "Tag Colors", "タグの色") }
    static var tagColor: String { tr("颜色", "顏色", "顏色", "Color", "色") }
    static var tagColorMixed: String { tr("拼色", "拼色", "拼色", "Mixed", "多色") }
    static var tagColorCustom: String { tr("自定义", "自訂", "自訂", "Custom", "カスタム") }
    static var tagTextWeight: String { tr("标签字重", "標籤字重", "標籤字重", "Tag font weight", "タグの文字の太さ") }
    static var tagWeightRegular: String { tr("常规", "一般", "一般", "Regular", "標準") }
    static var tagWeightMedium: String { tr("半粗", "半粗", "半粗", "Semibold", "セミボールド") }
    static var tagWeightBold: String { tr("特粗", "特粗", "特粗", "Heavy", "極太") }
    static var tagColorSolid: String { tr("纯色", "純色", "純色", "Solid", "単色") }
    static var addColor: String { tr("增加颜色", "增加顏色", "新增顏色", "Add Color", "色を追加") }
    static var removeColor: String { tr("移除颜色", "移除顏色", "移除顏色", "Remove Color", "色を削除") }
    static var cardTagsHint: String { tr("输入后按回车添加，最多 15 个；会显示在通行证背面。", "輸入後按 Return 加入，最多 15 個；會顯示在通行證背面。", "輸入後按 Return 新增，最多 15 個；會顯示在通行證背面。", "Press Return to add. Up to 15 tags, shown on the pass back.", "入力後Returnで追加。最大15個、パス裏面に表示します。") }
    static var tagCatalogLoading: String { tr("正在载入 Tag 库", "正在載入 Tag 庫", "正在載入 Tag 庫", "Loading Tag library", "Tagライブラリを読み込み中") }
    static var tagCatalogRetry: String { tr("Tag 库载入失败，点按重试", "Tag 庫載入失敗，點按重試", "Tag 庫載入失敗，點按重試", "Tag library unavailable. Tap to retry.", "Tagライブラリを読み込めません。タップして再試行") }
    static var tagCatalogSource: String { tr("App 内置库", "App 內建庫", "App 內建庫", "Bundled library", "アプリ内蔵ライブラリ") }
    static var tagCatalogRemote: String { tr("线上 Tag 库", "線上 Tag 庫", "線上 Tag 庫", "Online library", "オンラインライブラリ") }
    static var tagCatalogCache: String { tr("线上库缓存", "線上庫快取", "線上庫快取", "Cached online library", "オンラインライブラリのキャッシュ") }
    static var tagCatalogMaintenance: String { tr("线上库维护中，暂用本地数据", "線上庫維護中，暫用本機資料", "線上庫維護中，暫用本機資料", "Online library under maintenance; using local data", "オンラインライブラリはメンテナンス中のため、端末内のデータを使用しています") }
    static var tagCatalogFallback: String { tr("线上库暂时无法连接，已保留本地数据", "暫時無法連接線上庫，已保留本機資料", "暫時無法連線至線上庫，已保留本機資料", "Online library unavailable; local data retained", "オンラインライブラリに接続できないため、端末内のデータを保持しています") }
    static var tagCatalogRefresh: String { tr("刷新 Tag 库", "重新整理 Tag 庫", "重新整理 Tag 庫", "Refresh library", "ライブラリを更新") }
    static var tagMoveUp: String { tr("上移", "上移", "上移", "Move up", "上へ") }
    static var tagMoveDown: String { tr("下移", "下移", "下移", "Move down", "下へ") }
    static var tagCatalogInfo: String { tr("Tag 库信息", "Tag 庫資訊", "Tag 庫資訊", "Library information", "ライブラリ情報") }
    static var tagCatalogChanges: String { tr("变更日志", "變更日誌", "更新記錄", "Changelog", "更新履歴") }
    static var tagCatalogNoChanges: String { tr("此版本未附带变更记录", "此版本未附帶變更記錄", "此版本未附帶更新記錄", "No changelog included in this version", "このバージョンに更新履歴はありません") }
    static var tagRecent: String { tr("最近", "最近", "最近", "Recent", "最近") }
    static var tagFrequent: String { tr("常用", "常用", "常用", "Frequent", "よく使う") }
    static var tagAll: String { tr("全部", "全部", "全部", "All", "すべて") }
    static var tagHistoryEmpty: String { tr("暂无使用记录", "暫無使用記錄", "尚無使用記錄", "No usage history yet", "使用履歴はまだありません") }
    static var tagClearHistory: String { tr("清空使用记录", "清空使用記錄", "清除使用記錄", "Clear usage history", "使用履歴を消去") }
    static var tagSource: String { tr("来源", "來源", "來源", "Source", "提供元") }
    static var tagLibrary: String { tr("Tag 库", "Tag 庫", "Tag 庫", "Tag Library", "Tagライブラリ") }
    static var browseTagLibrary: String { tr("浏览 Tag 库", "瀏覽 Tag 庫", "瀏覽 Tag 庫", "Browse Tag Library", "Tagライブラリを見る") }
    static var searchTags: String { tr("搜索所有 IP 和 Tag", "搜尋所有 IP 和 Tag", "搜尋所有 IP 和 Tag", "Search all IPs and tags", "作品・Tagを検索") }
    static var browseByIP: String { tr("按 IP 浏览", "按 IP 瀏覽", "依 IP 瀏覽", "Browse by IP", "作品別に見る") }
    static func tagsAvailable(_ count: Int) -> String { tr("\(count) 个 Tag", "\(count) 個 Tag", "\(count) 個 Tag", "\(count) tags", "\(count)件のTag") }
    static var noTagResults: String { tr("没有找到 Tag", "找不到 Tag", "找不到 Tag", "No Tags Found", "Tagが見つかりません") }
    static var followStatus: String { tr("互关状态 / 返图进度", "互關狀態 / 返圖進度", "互關狀態 / 返圖進度", "Follow / photo status", "フォロー・返礼状況") }
    static var needsPhotoReturn: String { tr("需要返图", "需要返圖", "需要返圖", "Needs photo return", "写真返却が必要") }
    static var exchangedFreebie: String { tr("交换过无料", "交換過無料", "交換過無料配布", "Freebie exchanged", "無配交換済み") }
    static var notMeQRProfileCode: String { tr("这不是有效的 MeQR 交换码。", "這不是有效的 MeQR 交換碼。", "這不是有效的 MeQR 交換碼。", "This is not a valid MeQR profile code.", "有効なMeQR交換コードではありません。") }
    static var photoPermissionNeeded: String { tr("需要相册权限才能保存图片。", "需要相簿權限才能儲存圖片。", "需要照片權限才能儲存圖片。", "Photo permission is needed to save the image.", "画像を保存するには写真へのアクセスが必要です。") }
    static var cameraPermissionNeeded: String { tr("需要相机权限才能扫描 MeQR 交换码。", "需要相機權限才能掃描 MeQR 交換碼。", "需要相機權限才能掃描 MeQR 交換碼。", "Camera permission is needed to scan MeQR codes.", "MeQRコードをスキャンするにはカメラへのアクセスが必要です。") }
    static var couldNotSave: String { tr("无法保存", "無法儲存", "無法儲存", "Could Not Save", "保存できません") }
    static var tryAgain: String { tr("无法保存，请重试。", "無法儲存，請再試一次。", "無法儲存，請再試一次。", "Please try again.", "もう一度お試しください。") }
    static var enterCardName: String { tr("请输入卡片名称。", "請輸入卡片名稱。", "請輸入卡片名稱。", "Please enter a card name.", "カード名を入力してください。") }
    static var enterQRContent: String { tr("请输入二维码内容。", "請輸入 QR Code 內容。", "請輸入 QR Code 內容。", "Please enter the QR code content.", "QRコードの内容を入力してください。") }
    static func saveFailedWithReason(_ reason: String) -> String { tr("保存失败：\(reason)", "儲存失敗：\(reason)", "儲存失敗：\(reason)", "Save failed: \(reason)", "保存に失敗しました：\(reason)") }
    static func exchangeIntroUsage(_ count: String) -> String { tr("\(count) / 25 汉字", "\(count) / 25 漢字", "\(count) / 25 漢字", "\(count) / 25 CJK characters", "\(count) / 25 文字") }
    static var previewSampleTags: [String] {
        switch AppSettings.shared.resolvedLanguage {
        case .system, .en:
            return ["Hatsune Miku", "Convention", "Photography"]
        case .zhHans:
            return ["初音未来", "漫展", "摄影"]
        case .zhHantHK:
            return ["初音未來", "漫展", "攝影"]
        case .zhHantTW:
            return ["初音未來", "漫展", "攝影"]
        case .ja:
            return ["初音ミク", "即売会", "写真"]
        }
    }
    static var longPressToReorder: String { tr("长按卡片排序", "長按卡片排序", "長按卡片排序", "Long press to reorder", "長押しして並べ替え") }

    // Widget
    static var widgetSettings: String { tr("小组件设置", "小工具設定", "小工具設定", "Widget Settings", "ウィジェット設定") }
    static var widgetDisplay: String { tr("显示", "顯示", "顯示", "Display", "表示") }
    static var widgetBackground: String { tr("背景", "背景", "背景", "Background", "背景") }
    static var showQR: String { tr("显示 QR", "顯示 QR", "顯示 QR", "Show QR", "QRを表示") }
    static var useClusterBackgroundColor: String { tr("使用卡片背景色", "使用卡片背景色", "使用卡片背景色", "Use Card Background", "カードの背景色を使う") }
    static var useCustomBackground: String { tr("使用自定义背景", "使用自訂背景", "使用自訂背景", "Use Custom Background", "カスタム背景を使う") }
    static var selectBackgroundImage: String { tr("选择背景图", "選擇背景圖", "選擇背景圖", "Select Background Image", "背景画像を選択") }
    static var changeBackgroundImage: String { tr("更换背景图", "更換背景圖", "更換背景圖", "Change Background Image", "背景画像を変更") }
    static var removeBackground: String { tr("移除背景", "移除背景", "移除背景", "Remove Background", "背景を削除") }
    static var opacity: String { tr("不透明度", "不透明度", "不透明度", "Opacity", "不透明度") }
    static var widgetPreview: String { tr("Widget 预览", "Widget 預覽", "Widget 預覽", "Widget Preview", "ウィジェットプレビュー") }
    static var widgetBackgroundPosition: String { tr("背景位置", "背景位置", "背景位置", "Background Position", "背景位置") }
    static var widgetSize: String { tr("尺寸", "尺寸", "尺寸", "Size", "サイズ") }
    static var widgetSmall: String { tr("小号", "小型", "小型", "Small", "小") }
    static var widgetMedium: String { tr("中号", "中型", "中型", "Medium", "中") }
    static var widgetLarge: String { tr("大号", "大型", "大型", "Large", "大") }
    static var horizontal: String { tr("水平", "水平", "水平", "Horizontal", "横") }
    static var vertical: String { tr("垂直", "垂直", "垂直", "Vertical", "縦") }

    // About
    static var versionBuild: String { tr("版本", "版本", "版本", "Version", "バージョン") }
    static var build: String { tr("构建", "構建", "建置", "Build", "ビルド") }
    static var website: String { tr("跳转官网", "前往官網", "前往官網", "Open Website", "公式サイトを開く") }
    static var websiteFooter: String { tr("点击上面的按钮可以前往 MeQR 官网。", "點擊上面的按鈕可以前往 MeQR 官網。", "點擊上面的按鈕可以前往 MeQR 官網。", "Tap the button above to open the MeQR website.", "上のボタンからMeQR公式サイトを開けます。") }
    static var privacyFooter: String { tr("这个链接会跳到官网的隐私政策页面。", "這個連結會跳到官網的私隱政策頁面。", "這個連結會開啟官網的隱私權政策頁面。", "This link opens the privacy policy on the MeQR website.", "このリンクはMeQR公式サイトのプライバシーポリシーを開きます。") }
    static var email: String { tr("邮箱", "電郵", "電子郵件", "Email", "メール") }
    static var developerIntro: String { tr("开发者介绍", "開發者介紹", "開發者介紹", "Developer Intro", "開発者紹介") }
    static var developerStudent: String { tr("目前高中就读 初⚪︎未来重度依赖（）", "目前高中就讀 初⚪︎未來重度依賴（）", "目前高中就讀 初⚪︎未來重度依賴（）", "High school student, heavily dependent on Hat⚪︎ne Miku.", "高校生です。初⚪︎ミクにかなり依存しています。") }
    static var developerMadeForFun: String { tr("抱着玩一下的心态开发了这款软件", "抱着玩一下的心態開發了這款軟件", "抱著玩一下的心態開發了這款 App", "I started this app just for fun", "遊び半分でこのアプリを作り始めました") }
    static var developerUnexpected: String { tr("没想到后面功能越加越多", "沒想到後面功能越加越多", "沒想到後來功能越加越多", "then somehow kept adding more features", "気づいたら機能がどんどん増えていました") }
    static var developerHope: String { tr("希望大家喜欢:)", "希望大家喜歡:)", "希望大家喜歡:)", "Hope you like it :)", "気に入ってもらえたらうれしいです :)") }

    // Platform names
    static var wechat: String { tr("微信", "微信", "微信", "WeChat", "WeChat") }
    static var twitter: String { tr("X (推特)", "X (Twitter)", "X (Twitter)", "X (Twitter)", "X（Twitter）") }
    static var emailPlatform: String { tr("邮箱", "電郵", "電子郵件", "Email", "メール") }
    static var phone: String { tr("电话", "電話", "電話", "Phone", "電話") }
    static var custom: String { tr("自定义", "自訂", "自訂", "Custom", "カスタム") }
    static var xiaohongshu: String { tr("小红书", "小紅書", "小紅書", "Xiaohongshu", "小紅書") }
    static var bilibili: String { tr("B站", "B站", "B站", "Bilibili", "Bilibili") }
    static var douyinTikTok: String { tr("抖音", "抖音", "TikTok", "TikTok", "TikTok") }
    static var weibo: String { tr("微博", "微博", "微博", "Weibo", "微博") }

    // Legal & Sync — shared
    static var legalImportantUpdate: String { tr("重要更新", "重要更新", "重要更新", "Important Update", "重要なお知らせ") }
    static var legalReadAndAgree: String { tr("我已阅读并同意", "我已閱讀並同意", "我已閱讀並同意", "I have read and agree", "内容を確認し、同意します") }

    // 启动守则弹窗（用户使用守则）
    static var termsUpdateTitle: String { tr("我们更新了「用户使用守则」", "我們更新了「用戶使用守則」", "我們更新了「使用者守則」", "We've updated our Terms of Use", "利用規約を更新しました") }
    static var termsUpdateBody: String { tr("请阅读更新后的使用守则。多设备同步需你主动开启，开启后所选卡片资料和图片会上传到同步服务器。", "請閱讀更新後的使用守則。多設備同步需你主動開啟，開啟後所選卡片資料和圖片會上傳到同步伺服器。", "請閱讀更新後的使用者守則。多裝置同步需你主動開啟，開啟後所選卡片資料和圖片會上傳到同步伺服器。", "Please review the updated Terms of Use. Multi-device sync is opt-in; once enabled, the selected card data and images are uploaded to the sync server.", "更新後の利用規約をご確認ください。複数端末同期は任意で、有効にすると選択したカードのデータと画像が同期サーバーにアップロードされます。") }
    static var termsViewFull: String { tr("查看完整的用户使用守则", "查看完整的用戶使用守則", "查看完整的使用者守則", "View the full Terms of Use", "利用規約の全文を見る") }

    // 同步页隐私弹窗（隐私政策）
    static var privacySyncTitle: String { tr("多设备同步与隐私政策", "多設備同步與私隱政策", "多裝置同步與隱私權政策", "Multi-Device Sync & Privacy Policy", "複数端末同期とプライバシーポリシー") }
    static var privacySyncBody: String { tr("开启同步前请阅读隐私政策。同步会把你所选卡片和图片上传到 MeQR 服务器，传输使用 HTTPS，但不是端到端加密。", "開啟同步前請閱讀私隱政策。同步會把你所選卡片和圖片上傳到 MeQR 伺服器，傳輸使用 HTTPS，但不是端到端加密。", "開啟同步前請閱讀隱私權政策。同步會把你所選卡片和圖片上傳到 MeQR 伺服器，傳輸使用 HTTPS，但不是端對端加密。", "Please review the Privacy Policy before enabling sync. Syncing uploads your selected card and images to the MeQR server over HTTPS, but it is not end-to-end encrypted.", "同期を有効にする前にプライバシーポリシーをご確認ください。同期は選択したカードと画像をMeQRサーバーにアップロードします。通信はHTTPSですが、エンドツーエンド暗号化ではありません。") }
    static var privacyViewFull: String { tr("查看完整的隐私政策", "查看完整的私隱政策", "查看完整的隱私權政策", "View the full Privacy Policy", "プライバシーポリシーの全文を見る") }

    // 多设备同步主界面
    static var syncTitle: String { tr("多设备同步", "多設備同步", "多裝置同步", "Multi-Device Sync", "複数端末同期") }
    static var syncIntro1: String { tr("在多台手机上使用同一张卡片，包含二维码、Tag、头像、背景、头图和QQ人装饰。修改后请在本机点“立即同步”，再到另一台手机点一次。", "在多台手機上使用同一張卡片，包含 QR Code、Tag、頭像、背景、頭圖和QQ人裝飾。修改後請在本機點「立即同步」，再到另一台手機點一次。", "在多台手機上使用同一張卡片，包含 QR Code、Tag、頭像、背景、頭圖和QQ人裝飾。修改後請在本機點「立即同步」，再到另一台手機點一次。", "Use the same card on multiple phones, including QR codes, tags, avatar, background, banner, and QQ stickers. After editing, tap “Sync Now” here, then tap it again on the other phone.", "複数のスマートフォンで同じカード（QRコード、タグ、アイコン、背景、ヘッダー、QQ人デコレーション）を利用できます。編集後はこの端末で「今すぐ同期」をタップし、もう一方の端末でもう一度タップしてください。") }
    static var syncIntro2: String { tr("开启后，所选卡片和图片会存储在 MeQR 服务器。绑定码与公开交换码分开；只有经主设备确认的手机才能同步。每张卡片最多五台设备。", "開啟後，所選卡片和圖片會儲存在 MeQR 伺服器。綁定碼與公開交換碼分開；只有經主設備確認的手機才能同步。每張卡片最多五台設備。", "開啟後，所選卡片和圖片會儲存在 MeQR 伺服器。綁定碼與公開交換碼分開；只有經主裝置確認的手機才能同步。每張卡片最多五台裝置。", "Once enabled, the selected card and images are stored on the MeQR server. Binding codes are separate from public exchange codes; only phones approved by the owner device can sync. Each card supports up to five devices.", "有効にすると、選択したカードと画像がMeQRサーバーに保存されます。バインドコードは公開交換コードとは別で、所有者端末が承認したスマートフォンのみが同期できます。1枚のカードにつき最大5台までです。") }
    static var syncIntro3: String { tr("同步传输使用 HTTPS，但不是端到端加密；服务器会保存可读取的资料。请只上传你愿意存入云端的内容。", "同步傳輸使用 HTTPS，但不是端到端加密；伺服器會保存可讀取的資料。請只上傳你願意存入雲端的內容。", "同步傳輸使用 HTTPS，但不是端對端加密；伺服器會保存可讀取的資料。請只上傳你願意存入雲端的內容。", "Sync transfers use HTTPS but are not end-to-end encrypted; the server stores readable data. Only upload content you are comfortable storing in the cloud.", "同期はHTTPSを使用しますがエンドツーエンド暗号化ではありません。サーバーは読み取り可能なデータを保存します。クラウドに保存してもよい内容だけをアップロードしてください。") }
    static var syncLocalCards: String { tr("本机卡片", "本機卡片", "本機卡片", "Cards on This Device", "この端末のカード") }
    static var syncSelectCard: String { tr("选择卡片", "選擇卡片", "選擇卡片", "Select Card", "カードを選択") }
    static var syncSelectPlaceholder: String { tr("请选择", "請選擇", "請選擇", "Select", "選択してください") }
    static var syncRoleOwner: String { tr("主设备", "主設備", "主裝置", "Owner", "所有者端末") }
    static var syncRoleBound: String { tr("已绑定", "已綁定", "已綁定", "Bound", "バインド済み") }
    static var syncCloudVersion: String { tr("云端版本", "雲端版本", "雲端版本", "Cloud Version", "クラウドバージョン") }
    static var syncNow: String { tr("立即同步", "立即同步", "立即同步", "Sync Now", "今すぐ同期") }
    static var syncRefreshDevices: String { tr("刷新设备列表", "重新整理設備列表", "重新整理裝置列表", "Refresh Devices", "端末一覧を更新") }
    static var syncGenerateCode: String { tr("生成绑定码（10 分钟有效）", "生成綁定碼（10 分鐘有效）", "生成綁定碼（10 分鐘有效）", "Generate Binding Code (valid 10 min)", "バインドコードを生成（10分間有効）") }
    static var syncCopyCode: String { tr("复制绑定码", "複製綁定碼", "複製綁定碼", "Copy Binding Code", "バインドコードをコピー") }
    static var syncCopied: String { tr("已复制，请交给你自己的另一台手机", "已複製，請交給你自己的另一台手機", "已複製，請交給你自己的另一台手機", "Copied. Send it to your other phone.", "コピーしました。もう一方の端末で入力してください。") }
    static var syncStopOwner: String { tr("删除云端资料并停止同步", "刪除雲端資料並停止同步", "刪除雲端資料並停止同步", "Delete Cloud Data & Stop Sync", "クラウドデータを削除して同期を停止") }
    static var syncUnbind: String { tr("解除本机绑定", "解除本機綁定", "解除本機綁定", "Unbind This Device", "この端末のバインドを解除") }
    static var syncClearCredential: String { tr("清除本机同步凭证", "清除本機同步憑證", "清除本機同步憑證", "Clear Local Sync Credential", "この端末の同期資格情報を消去") }
    static var syncEnable: String { tr("将此卡片开启云端同步", "將此卡片開啟雲端同步", "將此卡片開啟雲端同步", "Enable Cloud Sync for This Card", "このカードのクラウド同期を有効にする") }
    static var syncBoundDevices: String { tr("已绑定设备", "已綁定設備", "已綁定裝置", "Bound Devices", "バインド済み端末") }
    static var syncThisDevice: String { tr("（本机）", "（本機）", "（本機）", "(this device)", "（この端末）") }
    static var syncRemove: String { tr("移除", "移除", "移除", "Remove", "削除") }
    static var syncPendingDevices: String { tr("待确认设备 · 请核对设备名称", "待確認設備 · 請核對設備名稱", "待確認裝置 · 請核對裝置名稱", "Pending Devices · Verify the device name", "承認待ちの端末 · 端末名を確認してください") }
    static func syncAllow(_ name: String) -> String { tr("允许 \(name) 加入", "允許 \(name) 加入", "允許 \(name) 加入", "Allow \(name) to Join", "\(name) の参加を許可") }
    static var syncAllowed: String { tr("已允许，请在新手机上检查确认结果", "已允許，請在新手機上檢查確認結果", "已允許，請在新手機上檢查確認結果", "Approved. Check the result on the new phone.", "承認しました。新しい端末で結果を確認してください。") }
    static var syncJoinSection: String { tr("从另一台手机加入", "從另一台手機加入", "從另一台手機加入", "Join from Another Phone", "別の端末から参加") }
    static var syncJoinPlaceholder: String { "XXXX-XXXX-XXXX-XXXX" }
    static var syncApplyJoin: String { tr("申请加入", "申請加入", "申請加入", "Request to Join", "参加を申請") }
    static var syncCheckJoin: String { tr("检查主设备确认结果", "檢查主設備確認結果", "檢查主裝置確認結果", "Check Approval Result", "所有者端末の承認結果を確認") }
    static var syncCancelJoin: String { tr("取消本机申请", "取消本機申請", "取消本機申請", "Cancel This Request", "この端末の申請をキャンセル") }
    static var syncJoinHint: String { tr("加入会新增一张卡片，不覆盖本机已有卡片。申请后，请在主设备刷新设备列表并确认。取消本机申请不会撤销已获确认的设备，请由主设备移除。", "加入會新增一張卡片，不覆蓋本機已有卡片。申請後，請在主設備重新整理設備列表並確認。取消本機申請不會撤銷已獲確認的設備，請由主設備移除。", "加入會新增一張卡片，不覆蓋本機已有卡片。申請後，請在主裝置重新整理裝置列表並確認。取消本機申請不會撤銷已獲確認的裝置，請由主裝置移除。", "Joining adds a new card without overwriting existing cards. After requesting, refresh the device list on the owner device to approve. Canceling your request does not revoke an already-approved device; remove it from the owner device instead.", "参加すると新しいカードが追加され、既存のカードは上書きされません。申請後は所有者端末で端末一覧を更新して承認してください。申請のキャンセルは承認済み端末を取り消しません。所有者端末から削除してください。") }
    static var syncSyncing: String { tr("正在同步…", "正在同步…", "正在同步…", "Syncing…", "同期中…") }
    static var syncDone: String { tr("同步完成", "同步完成", "同步完成", "Sync Complete", "同期が完了しました") }
    static var syncEnabled: String { tr("已开启同步，可以生成绑定码了", "已開啟同步，可以生成綁定碼了", "已開啟同步，可以生成綁定碼了", "Sync enabled. You can now generate a binding code.", "同期を有効にしました。バインドコードを生成できます。") }
    static var syncWaitingOwner: String { tr("等待主设备确认。请在主设备刷新设备列表。", "等待主設備確認。請在主設備重新整理設備列表。", "等待主裝置確認。請在主裝置重新整理裝置列表。", "Waiting for owner approval. Refresh the device list on the owner device.", "所有者端末の承認待ちです。所有者端末で端末一覧を更新してください。") }
    static var syncJoined: String { tr("已加入，卡片和图片已下载", "已加入，卡片和圖片已下載", "已加入，卡片和圖片已下載", "Joined. Card and images downloaded.", "参加しました。カードと画像をダウンロードしました。") }
    static var syncStopped: String { tr("已停止同步，本机卡片已保留", "已停止同步，本機卡片已保留", "已停止同步，本機卡片已保留", "Sync stopped. Cards on this device are kept.", "同期を停止しました。この端末のカードは保持されています。") }
    static var syncStoppedLocal: String { tr("本机已停止同步", "本機已停止同步", "本機已停止同步", "Sync stopped on this device", "この端末の同期を停止しました") }

    // 同步冲突/确认弹窗
    static var syncConflictTitle: String { tr("两台设备都有修改", "兩台設備都有修改", "兩台裝置都有修改", "Both Devices Have Changes", "両方の端末で変更があります") }
    static var syncConflictLocal: String { tr("用本机版本更新云端", "用本機版本更新雲端", "用本機版本更新雲端", "Keep Local & Update Cloud", "ローカルを保持してクラウドを更新") }
    static var syncConflictRemote: String { tr("使用云端版本覆盖本机", "使用雲端版本覆蓋本機", "使用雲端版本覆蓋本機", "Use Cloud & Overwrite Local", "クラウドを使用してローカルを上書き") }
    static var syncConflictLater: String { tr("暂不处理", "暫不處理", "暫不處理", "Not Now", "後で") }
    static var syncConflictMessage: String { tr("被覆盖的修改不会合并。需要保留两份时，请先备份本机卡片。", "被覆蓋的修改不會合併。需要保留兩份時，請先備份本機卡片。", "被覆蓋的修改不會合併。需要保留兩份時，請先備份本機卡片。", "Overwritten changes are not merged. If you need to keep both, back up the local card first.", "上書きされる変更は統合されません。両方を残す必要がある場合は、先にローカルのカードをバックアップしてください。") }
    static var syncDisconnectTitle: String { tr("停止同步？", "停止同步？", "停止同步？", "Stop Sync?", "同期を停止しますか？") }
    static var syncDisconnectOwner: String { tr("删除云端资料", "刪除雲端資料", "刪除雲端資料", "Delete Cloud Data", "クラウドデータを削除") }
    static var syncDisconnectMember: String { tr("解除绑定", "解除綁定", "解除綁定", "Unbind", "バインド解除") }
    static var syncDisconnectMessage: String { tr("本机卡片会保留。删除云端资料后，所有设备都将停止同步；其他手机已经下载的副本仍会保留。", "本機卡片會保留。刪除雲端資料後，所有設備都將停止同步；其他手機已經下載的副本仍會保留。", "本機卡片會保留。刪除雲端資料後，所有裝置都將停止同步；其他手機已經下載的副本仍會保留。", "Cards on this device are kept. Deleting cloud data stops sync for all devices; copies already downloaded on other phones remain.", "この端末のカードは保持されます。クラウドデータを削除すると全端末の同期が停止します。他の端末にダウンロード済みのコピーは残ります。") }
    static var syncClearTitle: String { tr("清除本机凭证？", "清除本機憑證？", "清除本機憑證？", "Clear Local Credential?", "この端末の資格情報を消去しますか？") }
    static var syncClearAction: String { tr("清除凭证", "清除憑證", "清除憑證", "Clear Credential", "資格情報を消去") }
    static var syncClearMessage: String { tr("此操作不删除云端资料，不撤销其他设备。主设备清除凭证后会失去云端管理权限，请优先使用上方的停止同步。", "此操作不刪除雲端資料，不撤銷其他設備。主設備清除憑證後會失去雲端管理權限，請優先使用上方的停止同步。", "此操作不刪除雲端資料，不撤銷其他裝置。主裝置清除憑證後會失去雲端管理權限，請優先使用上方的停止同步。", "This does not delete cloud data or revoke other devices. Clearing the owner credential removes cloud management access; prefer “Stop Sync” above.", "この操作はクラウドデータを削除せず、他の端末も取り消しません。所有者端末で資格情報を消去するとクラウド管理権限を失います。上記の「同期を停止」を優先してください。") }

    // 同步错误串
    static var syncErrToken: String { tr("无法生成设备凭证", "無法生成設備憑證", "無法生成裝置憑證", "Could not generate a device credential.", "端末の資格情報を生成できませんでした。") }
    static var syncErrReadCredential: String { tr("无法读取同步凭证，请解锁手机后重试", "無法讀取同步憑證，請解鎖手機後重試", "無法讀取同步憑證，請解鎖手機後重試", "Could not read the sync credential. Unlock your phone and retry.", "同期資格情報を読み取れません。端末のロックを解除して再試行してください。") }
    static var syncErrSaveCredential: String { tr("无法保存同步凭证", "無法儲存同步憑證", "無法儲存同步憑證", "Could not save the sync credential.", "同期資格情報を保存できませんでした。") }
    static var syncErrUpdateCredential: String { tr("无法更新同步凭证", "無法更新同步憑證", "無法更新同步憑證", "Could not update the sync credential.", "同期資格情報を更新できませんでした。") }
    static func syncErrUnavailable(_ code: Int) -> String { tr("同步服务暂时不可用（\(code)）", "同步服務暫時不可用（\(code)）", "同步服務暫時不可用（\(code)）", "Sync service unavailable (\(code)).", "同期サービスは現在利用できません（\(code)）。") }
    static var syncErrResponseLarge: String { tr("同步响应过大", "同步回應過大", "同步回應過大", "Sync response too large.", "同期レスポンスが大きすぎます。") }
    static func syncErrImageRead(_ kind: String) -> String {
        let zhHans = kind == "avatar" ? "头像" : kind == "background" ? "背景" : "头图"
        let zhHantHK = kind == "avatar" ? "頭像" : kind == "background" ? "背景" : "頭圖"
        let zhHantTW = kind == "avatar" ? "頭像" : kind == "background" ? "背景" : "橫幅"
        let en = kind == "avatar" ? "avatar" : kind == "background" ? "background" : "banner"
        let ja = kind == "avatar" ? "プロフィール" : kind == "background" ? "背景" : "バナー"
        return tr("无法读取\(zhHans)图片", "無法讀取\(zhHantHK)圖片", "無法讀取\(zhHantTW)圖片", "Could not read the \(en) image.", "\(ja)画像を読み取れませんでした。")
    }
    static var syncErrInvalidRequest: String { tr("同步请求无效，请检查资料后重试", "同步請求無效，請檢查資料後重試", "同步請求無效，請檢查資料後重試", "The sync request is invalid. Check the card data and try again.", "同期リクエストが無効です。カードの内容を確認して再試行してください。") }
    static var syncErrAuthorization: String { tr("同步授权已失效，请重新绑定设备", "同步授權已失效，請重新綁定裝置", "同步授權已失效，請重新綁定裝置", "Sync authorization has expired. Bind this device again.", "同期の認証が無効です。この端末をもう一度バインドしてください。") }
    static var syncErrNotFound: String { tr("同步资料不存在，请重新绑定", "同步資料不存在，請重新綁定", "同步資料不存在，請重新綁定", "The synced data was not found. Bind this device again.", "同期データが見つかりません。もう一度バインドしてください。") }
    static var syncErrJoinExpired: String { tr("绑定申请已失效，请重新申请", "綁定申請已失效，請重新申請", "綁定申請已失效，請重新申請", "The binding request expired. Request access again.", "バインド申請の期限が切れています。もう一度申請してください。") }
    static var syncErrImageLarge: String { tr("图片过大，请先调整图片", "圖片過大，請先調整圖片", "圖片過大，請先調整圖片", "Image too large. Resize it first.", "画像が大きすぎます。先にサイズを調整してください。") }
    static var syncErrUploadVerify: String { tr("上传图片校验失败", "上傳圖片校驗失敗", "上傳圖片校驗失敗", "Image upload verification failed.", "画像アップロードの検証に失敗しました。") }
    static var syncErrFormatUnsupported: String { tr("同步资料格式不支持", "同步資料格式不支援", "同步資料格式不支援", "Unsupported sync data format.", "同期データの形式がサポートされていません。") }
    static var syncErrImageVerify: String { tr("图片校验失败，未修改本地资料", "圖片校驗失敗，未修改本地資料", "圖片校驗失敗，未修改本地資料", "Image verification failed; local data unchanged.", "画像の検証に失敗しました。ローカルデータは変更されていません。") }
    static var syncErrConflict: String { tr("两台设备都修改了资料。请选择保留本机版本或使用云端版本；使用云端前可先复制本地卡片。", "兩台設備都修改了資料。請選擇保留本機版本或使用雲端版本；使用雲端前可先複製本地卡片。", "兩台裝置都修改了資料。請選擇保留本機版本或使用雲端版本；使用雲端前可先複製本地卡片。", "Both devices changed the data. Choose to keep the local version or use the cloud version; copy the local card before using the cloud version.", "両方の端末でデータが変更されています。ローカル版を保持するかクラウド版を使用するかを選択してください。クラウド版を使用する前にローカルのカードをコピーしてください。") }
    static var syncErrDeviceIncomplete: String { tr("同步服务返回的设备信息不完整", "同步服務返回的設備資訊不完整", "同步服務返回的裝置資訊不完整", "The sync service returned incomplete device information.", "同期サービスが返した端末情報が不完全です。") }
    static var syncErrInvalidCode: String { tr("请输入 XXXX-XXXX-XXXX-XXXX 格式的绑定码", "請輸入 XXXX-XXXX-XXXX-XXXX 格式的綁定碼", "請輸入 XXXX-XXXX-XXXX-XXXX 格式的綁定碼", "Enter a binding code in XXXX-XXXX-XXXX-XXXX format.", "XXXX-XXXX-XXXX-XXXX 形式のバインドコードを入力してください。") }
    static var syncErrJoinCorrupt: String { tr("本机加入信息已损坏，请重新申请", "本機加入資訊已損壞，請重新申請", "本機加入資訊已損壞，請重新申請", "This device's join data is corrupted. Request again.", "この端末の参加情報が破損しています。再度申請してください。") }

    // 同步撤销 alert
    static var recoveryManageSection: String { tr("管理各卡片的引继码", "管理各卡片的引繼碼", "管理各卡片的引繼碼", "Manage Each Card's Recovery Code", "カードごとの引き継ぎコード管理") }
    static var syncRecoveryRevoked: String { tr("本机已被引继下线，多设备同步已断开。卡片保留在本机。", "本機已因引繼而離線，跨裝置同步已中斷。卡片仍保留在本機。", "本機已因引繼而離線，多裝置同步已中斷。卡片仍保留在本機。", "This device was signed out by a recovery. Multi-device sync is disconnected. Your card stays on this device.", "引き継ぎにより、この端末の同期が解除されました。カードはこの端末に残っています。") }
    static var syncRebind: String { tr("重新绑定", "重新綁定", "重新綁定", "Link Again", "再連携する") }
    static var syncRevokedTitle: String { tr("同步已被主设备移除", "同步已被主設備移除", "同步已被主裝置移除", "Sync Removed by Owner", "所有者端末により同期が解除されました") }
    static var syncRevokedMessage: String { tr("主设备已取消本机的同步权限，本机上对应的同步卡片已自动删除。", "主設備已取消本機的同步權限，本機上對應的同步卡片已自動刪除。", "主裝置已取消本機的同步權限，本機上對應的同步卡片已自動刪除。", "The owner device revoked this device's sync access. The corresponding synced cards on this device were removed.", "所有者端末がこの端末の同期権限を取り消しました。この端末上の対応する同期カードは削除されました。") }
    static var syncErrRateLimit: String { tr("请求太频繁，请稍后重试", "請求過於頻密，請稍後再試", "請求過於頻繁，請稍後再試", "Too many requests. Try again later.", "リクエストが多すぎます。しばらくしてからもう一度お試しください。") }

    static var recoveryTitle: String { tr("引继码", "引繼碼", "引繼碼", "Recovery Code", "引き継ぎコード") }
    static var recoveryGenerate: String { tr("生成引继码", "產生引繼碼", "產生引繼碼", "Generate Recovery Code", "引き継ぎコードを発行") }
    static var recoveryGenerateWithBackup: String { tr("生成引继码（先备份到云端）", "產生引繼碼（先備份至雲端）", "產生引繼碼（先備份到雲端）", "Back Up and Generate Code", "クラウドにバックアップしてコードを発行") }
    static var recoveryRegenerate: String { tr("重新生成", "重新產生", "重新產生", "Regenerate", "再発行") }
    static func recoveryGeneratedAt(_ date: String) -> String { tr("已生成于 \(date)", "已於 \(date) 產生", "已於 \(date) 產生", "Generated on \(date)", "発行日時 \(date)") }
    static var recoveryBackupNote: String { tr("生成引继码时，会先把这张卡片备份到云端并开启多设备同步。", "產生引繼碼時，會先將這張卡片備份至雲端，並開啟跨裝置同步。", "產生引繼碼時，會先將這張卡片備份到雲端，並開啟多裝置同步。", "Generating a code first backs up this card to the cloud and turns on multi-device sync.", "発行する前に、このカードをクラウドにバックアップし、複数端末での同期を有効にします。") }
    static var recoveryExistingNote: String { tr("引继码只在生成时显示。找不到原码时，可以重新生成。", "引繼碼只會在產生時顯示。如找不到原有的碼，可重新產生。", "引繼碼只會在產生時顯示。找不到原本的碼時，可以重新產生。", "The code is shown only when generated. If you've lost it, generate a new one.", "コードは発行時にのみ表示されます。紛失した場合は再発行できます。") }
    static var recoveryWarning: String { tr("引继码长期有效，只能使用一次。使用后原码失效，系统会自动生成新码，其他已绑定设备也会下线。请妥善保存。", "引繼碼長期有效，只可使用一次。使用後原碼即失效，系統會自動產生新碼，其他已綁定裝置亦會離線。請妥善保管。", "引繼碼長期有效，只能使用一次。使用後原碼會失效，系統會自動產生新碼，其他已綁定裝置也會離線。請妥善保存。", "The code doesn't expire and can be used once. Using it replaces it with a new code and signs out all other linked devices. Keep it somewhere safe.", "引き継ぎコードに有効期限はなく、一度だけ使えます。使用すると元のコードは無効になり、新しいコードが自動で発行され、ほかの連携端末の同期が解除されます。大切に保管してください。") }
    static var recoveryRotateWarning: String { tr("生成新引继码后，原来的引继码会立即失效。", "產生新引繼碼後，原有的引繼碼會立即失效。", "產生新的引繼碼後，原本的引繼碼會立即失效。", "Generating a new code immediately invalidates the old one.", "再発行すると、以前の引き継ぎコードはすぐに無効になります。") }
    static var recoveryRestore: String { tr("用引继码恢复", "使用引繼碼復原", "使用引繼碼還原", "Restore With a Recovery Code", "引き継ぎコードで復元") }
    static var recoveryRestoreNote: String { tr("输入 20 位引继码，从云端恢复卡片。使用后，其他已绑定设备会下线。", "輸入 20 位引繼碼，從雲端復原卡片。使用後，其他已綁定裝置會離線。", "輸入 20 位引繼碼，從雲端還原卡片。使用後，其他已綁定裝置會離線。", "Enter the 20-character code to restore your card from the cloud. This signs out all other linked devices.", "20文字の引き継ぎコードを入力すると、クラウドからカードを復元できます。復元すると、ほかの連携端末の同期が解除されます。") }
    static var recoveryResume: String { tr("继续恢复", "繼續復原", "繼續還原", "Resume Restore", "復元を再開") }
    static var recoveryResumeNote: String { tr("引继码已核销，可以继续恢复卡片。", "引繼碼已使用，可以繼續復原卡片。", "引繼碼已使用，可以繼續還原卡片。", "The recovery code has been redeemed. You can resume restoring your card.", "引き継ぎコードは確認済みです。カードの復元を再開できます。") }
    static var recoveryRestored: String { tr("卡片已恢复", "卡片已復原", "卡片已還原", "Card Restored", "カードを復元しました") }
    static var recoverySaveNewCode: String { tr("请立即保存这个新码", "請立即保存這個新碼", "請立即保存這組新碼", "Save this new code now.", "新しいコードを今すぐ保存してください。") }
    static var recoveryErrInvalid: String { tr("请输入有效的 20 位引继码", "請輸入有效的 20 位引繼碼", "請輸入有效的 20 位引繼碼", "Enter a valid 20-character recovery code.", "有効な20文字の引き継ぎコードを入力してください。") }
    static var recoveryErrUsed: String { tr("引继码不存在或已被使用", "引繼碼不存在或已被使用", "引繼碼不存在或已被使用", "This recovery code doesn't exist or has already been used.", "引き継ぎコードが見つからないか、すでに使用されています。") }
    static var recoveryErrIssueLimit: String { tr("引继码每小时最多重新生成一次", "引繼碼每小時最多重新產生一次", "引繼碼每小時最多重新產生一次", "You can regenerate a recovery code once per hour.", "引き継ぎコードの再発行は1時間に1回までです。") }
    static var close: String { tr("关闭", "關閉", "關閉", "Close", "閉じる") }

    // 删除同步卡片保护（MainView）
    static var deleteStopSyncFirst: String { tr("请先在“更多设置 → 多设备同步”中停止此卡片的同步，再删除本机卡片。", "請先在「更多設定 → 多設備同步」中停止此卡片的同步，再刪除本機卡片。", "請先在「更多設定 → 多裝置同步」中停止此卡片的同步，再刪除本機卡片。", "Stop sync for this card in “More Settings → Multi-Device Sync” before deleting it.", "このカードを削除する前に、「その他の設定 → 複数端末同期」で同期を停止してください。") }

    // 引导页快捷入口
    static var onboardingSyncEntry: String { tr("使用同步码，从另一台手机快速开始", "使用同步碼，從另一台手機快速開始", "使用同步碼，從另一台手機快速開始", "Start quickly from another phone with a sync code", "同期コードを使って別の端末からすばやく始める") }

    // 数据恢复 / 启动错误
    static var localDataUnavailable: String { tr("无法载入本地数据", "無法載入本機資料", "無法載入本機資料", "Unable to Load Local Data", "ローカルデータを読み込めません") }
    static var unknownError: String { tr("未知错误", "未知錯誤", "未知錯誤", "Unknown Error", "不明なエラー") }
    static var localDataTemporarilyUnavailable: String { tr("本地数据暂时无法载入", "本機資料暫時無法載入", "本機資料暫時無法載入", "Local Data Temporarily Unavailable", "ローカルデータを一時的に読み込めません") }
    static func recoveryModeMessage(_ detail: String) -> String { tr("App 已进入临时恢复模式，本次修改不会保存。原有数据没有被删除。\n\n\(detail)", "App 已進入臨時復原模式，本次修改不會儲存。原有資料沒有被刪除。\n\n\(detail)", "App 已進入臨時復原模式，本次修改不會儲存。原有資料沒有被刪除。\n\n\(detail)", "The app entered temporary recovery mode. Changes will not be saved. Your existing data has not been deleted.\n\n\(detail)", "アプリは一時復旧モードに入りました。変更は保存されません。既存のデータは削除されていません。\n\n\(detail)") }

    // 公告
    static var announcementHistory: String { tr("历史通知", "歷史通知", "歷史通知", "Announcement History", "過去のお知らせ") }
    static var retry: String { tr("重试", "重試", "重試", "Retry", "再試行") }

    static var updateAvailable: String { tr("发现新版本", "發現新版本", "發現新版本", "New Version Available", "新しいバージョンがあります") }
    static func updateAvailableTitle(_ version: String) -> String { tr("发现新版本 \(version)", "發現新版本 \(version)", "發現新版本 \(version)", "New Version \(version)", "新しいバージョン \(version)") }
    static var updateLater: String { tr("稍后", "稍後", "稍後", "Later", "後で") }
    static var updateNow: String { tr("去更新", "前往更新", "前往更新", "Update", "アップデート") }

    // 默认活动（显示层按当前语言本地化，存储保持稳定 ID）
    static var defaultEventTitle: String { tr("自定义线下扩列", "自訂線下擴列", "自訂線下擴列", "Custom Offline Meetup", "カスタム対面オフ会") }
    static var defaultEventVenue: String { tr("现场", "現場", "現場", "On-site", "現地") }
    static var defaultEventDetails: String { tr("服务器展会列表还没配置时，可以先用这个活动归档认识记录。", "伺服器展會列表還沒設定時，可以先用這個活動歸檔認識記錄。", "伺服器展會列表還沒設定時，可以先用這個活動歸檔認識紀錄。", "Use this activity to file encounters before the server event list is configured.", "サーバーのイベント一覧がまだ設定されていない間、このイベントで出会いの記録を整理できます。") }
}
