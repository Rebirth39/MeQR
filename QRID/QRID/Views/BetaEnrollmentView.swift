import SwiftUI

/// 公测报名彩蛋：在「关于软件」连点版本号 5 次，输入触发词后出现。
/// 触发词（忽略首尾空格、拉丁部分不区分大小写）：重生Rebirth / 喜劳转扩 / beta / 3939
/// 文案由作者提供（1.9.0 beta版本测试App内报名.md），中文-only（面向中文粉丝的隐藏计划）。
/// iOS 没有第三页：点「加入公测计划」直接跳转 TestFlight。
struct BetaEnrollmentView: View {
    @Environment(\.dismiss) private var dismiss
    @AppStorage("betaEnrolled") private var enrolled = false
    @State private var page: Int = 0

    private let testFlightURL = URL(string: "https://testflight.apple.com/join/S2tmy3Vy")!
    private let privacyURL = URL(string: "https://meqrcode.cn/legal/#privacy")!

    /// PJSK 彩虹，与官网/生成器同一组色
    private var rainbow: LinearGradient {
        LinearGradient(colors: [
            Color(red: 0x39/255, green: 0xC5/255, blue: 0xBB/255),
            Color(red: 0x00/255, green: 0xA0/255, blue: 0xE9/255),
            Color(red: 0x88/255, green: 0xDD/255, blue: 0x44/255),
            Color(red: 0xEE/255, green: 0x11/255, blue: 0x66/255),
            Color(red: 0xFF/255, green: 0x99/255, blue: 0x00/255),
            Color(red: 0x88/255, green: 0x44/255, blue: 0x99/255),
        ], startPoint: .leading, endPoint: .trailing)
    }

    private let teal = Color(red: 0x39/255, green: 0xC5/255, blue: 0xBB/255)
    private let tealDeep = Color(red: 0x16/255, green: 0x8F/255, blue: 0x84/255)

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            rainbow
                .frame(height: 3)
                .frame(maxWidth: .infinity)

            Group {
                if page == 0 {
                    welcomePage
                } else {
                    notesPage
                }
            }
            .padding(.horizontal, 26)
            .padding(.top, 22)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        }
        .background(Color(uiColor: .systemBackground))
        .presentationDetents([.large])
        .presentationDragIndicator(.visible)
    }

    private var header: some View {
        HStack(spacing: 12) {
            Image("AboutAppIcon")
                .resizable()
                .scaledToFit()
                .frame(width: 46, height: 46)
                .clipShape(RoundedRectangle(cornerRadius: 11, style: .continuous))
            VStack(alignment: .leading, spacing: 3) {
                Text("喜劳转扩 MeQR")
                    .font(.system(size: 15, weight: .bold))
                Text("PUBLIC BETA · 公测计划")
                    .font(.system(size: 11, weight: .heavy))
                    .tracking(1.8)
                    .foregroundStyle(tealDeep)
            }
        }
    }

    // MARK: - 第一页：欢迎

    private var welcomePage: some View {
        VStack(alignment: .leading, spacing: 16) {
            header

            Text("发现这里的你，\n是骨灰级粉丝了。")
                .font(.system(size: 34, weight: .bold))
                .tracking(-0.5)
                .fixedSize(horizontal: false, vertical: true)

            Text("大家好，这里是重生Rebirth。能找到这个页面，说明你已经是「喜劳转扩MeQR」项目的骨灰级粉丝了。")
                .font(.system(size: 17))
                .foregroundStyle(.secondary)
                .lineSpacing(6)

            Text("欢迎来到「喜劳转扩MeQR」公测报名页面。在公测版里，你可以提前体验「喜劳转扩」App 的新功能，也可能遇到还在开发、尚未完全打磨好的功能。")
                .font(.system(size: 17))
                .foregroundStyle(.secondary)
                .lineSpacing(6)

            Spacer(minLength: 12)

            pageDots(active: 0)

            Button { withAnimation(.easeInOut(duration: 0.2)) { page = 1 } } label: {
                Text("感兴趣，往下看 →")
                    .font(.system(size: 17, weight: .bold))
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 15)
            }
            .buttonStyle(.borderedProminent)
            .tint(teal)
            .clipShape(Capsule())
            .padding(.bottom, 10)
        }
    }

    // MARK: - 第二页：注意事项（确认即跳转 TestFlight）

    private var notesPage: some View {
        VStack(alignment: .leading, spacing: 16) {
            header

            Text("参加公测前，请先了解这些事")
                .font(.system(size: 26, weight: .bold))
                .tracking(-0.3)

            ScrollView {
                VStack(alignment: .leading, spacing: 18) {
                    noteRow(index: "01") {
                        Text("App 内的提交工单功能已经开启。请前往左上角菜单 →「更多设置」→「提交工单」，向我们反馈公测版的问题。")
                        + Text("如果你决定参加公测，提交工单时 App 会将你的 MeQR通行码上传到服务器，方便我们后续联系你。").bold()
                        + Text("请不要通过工单上传网站提交，否则我们可能无法跟进，问题修复也会延后。").bold()
                    }
                    noteRow(index: "02") {
                        Text("提交工单时，App 也会上传软件使用日志").bold()
                        + Text("。我们会根据")
                        + Text("「喜劳转扩MeQR」隐私政策").foregroundStyle(tealDeep)
                        + Text("处理你的个人信息。")
                    }
                    .contentShape(Rectangle())
                    .onTapGesture { UIApplication.shared.open(privacyURL) }
                    noteRow(index: "03") {
                        Text("你会更频繁地收到更新。").bold()
                        + Text("新功能或问题修复完成后，我们会尽快发布更新（iOS 端通过 TestFlight 发放）。请及时更新到最新 beta 版本。")
                    }
                }
            }

            VStack(alignment: .leading, spacing: 8) {
                if !BetaBuild.isBeta {
                    Text("如果这些都没问题，欢迎加入公测计划。")
                        .font(.system(size: 15))
                        .foregroundStyle(.secondary)
                    Text("通过点击下面的「加入公测计划」按钮，你将跳转至TestFlight（Apple的测试版分发软件）下载我们的测试版软件。")
                        .font(.system(size: 13))
                        .foregroundStyle(.tertiary)
                }
                Text("如果你还不太想参加，也可以下拉这个表单退出。")
                    .font(.system(size: 15))
                    .foregroundStyle(.secondary)
            }

            pageDots(active: 1)

            HStack(spacing: 12) {
                Button { withAnimation(.easeInOut(duration: 0.2)) { page = 0 } } label: {
                    Text("返回")
                        .font(.system(size: 17, weight: .medium))
                        .frame(width: 88)
                        .padding(.vertical, 15)
                }
                .buttonStyle(.bordered)
                .clipShape(Capsule())

                if BetaBuild.isBeta {
                    Text("当前已是公测版本")
                        .font(.system(size: 17, weight: .bold))
                        .foregroundStyle(tealDeep)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 15)
                        .multilineTextAlignment(.center)
                } else {
                    Button {
                        enrolled = true
                        UIApplication.shared.open(testFlightURL)
                        dismiss()
                    } label: {
                        Text("加入公测计划")
                            .font(.system(size: 17, weight: .bold))
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 15)
                    }
                    .buttonStyle(.borderedProminent)
                    .tint(teal)
                    .clipShape(Capsule())
                }
            }
            .padding(.bottom, 10)
        }
    }

    // MARK: - 组件

    private func pageDots(active: Int) -> some View {
        HStack(spacing: 6) {
            ForEach(0..<2, id: \.self) { index in
                Capsule()
                    .fill(index == active ? tealDeep : Color.secondary.opacity(0.25))
                    .frame(width: index == active ? 18 : 6, height: 6)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.vertical, 4)
    }

    private func noteRow<Content: View>(index: String, @ViewBuilder content: () -> Content) -> some View {
        HStack(alignment: .top, spacing: 12) {
            Text(index)
                .font(.system(size: 13, weight: .heavy, design: .monospaced))
                .foregroundStyle(tealDeep)
                .padding(.top, 3)
            content()
                .font(.system(size: 16))
                .lineSpacing(5)
                .frame(maxWidth: .infinity, alignment: .leading)
        }
    }
}

// MARK: - 触发词判定

enum BetaEnrollment {
    static let triggerWords = ["重生rebirth", "喜劳转扩", "beta", "3939"]

    static func matches(_ input: String) -> Bool {
        let normalized = input.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        return triggerWords.contains(normalized)
    }
}
