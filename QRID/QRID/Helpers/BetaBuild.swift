import Foundation

/// 分发渠道的唯一判定来源。
/// 正式分发版=false；出 beta 构建时把它改成 true。
nonisolated enum BetaBuild {
    static let isBeta = false
}
