import Foundation
import UIKit
import Shared

final class SwiftReportExportBridge: NSObject, IosReportExportDelegate {
    private let pageWidth: CGFloat = 595
    private let pageHeight: CGFloat = 842
    private let marginX: CGFloat = 30
    private var contentWidth: CGFloat { pageWidth - marginX * 2 }
    private let contentBottom: CGFloat = 790
    private let contentTopContinuation: CGFloat = 68

    func exportAndSharePdf(
        title: String,
        periodSubtitle: String,
        fileName: String,
        transactions: [TransactionEntity],
        ledgerName: String?
    ) -> Bool {
        let nowMs = Int64(Date().timeIntervalSince1970 * 1000.0)
        var fullSubtitle = periodSubtitle
        if let ledgerName = ledgerName, !ledgerName.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            fullSubtitle += " • Sổ: \(ledgerName)"
        }
        fullSubtitle += " • Xuất: \(IosEntityFactory.shared.formatDateTime(timestamp: nowMs))"

        let sortedTransactions = transactions.sorted { $0.date > $1.date }
        let incomeList = sortedTransactions.filter { IosEntityFactory.shared.transactionTypeName(tx: $0) == "INCOME" }
        let expenseList = sortedTransactions.filter { IosEntityFactory.shared.transactionTypeName(tx: $0) == "EXPENSE" }

        let totalIncome = incomeList.reduce(0.0) { $0 + $1.amount }
        let totalExpense = expenseList.reduce(0.0) { $0 + $1.amount }
        let netSavings = totalIncome - totalExpense

        let expenseCategories = IosEntityFactory.shared.aggregateCategories(transactions: expenseList, fallbackName: "Khác")
        let incomeCategories = IosEntityFactory.shared.aggregateCategories(transactions: incomeList, fallbackName: "Thu nhập")

        let bounds = CGRect(x: 0, y: 0, width: pageWidth, height: pageHeight)
        let renderer = UIGraphicsPDFRenderer(bounds: bounds)

        let pdfData = renderer.pdfData { ctx in
            var pageNum = 1
            var currentY: CGFloat = 108

            func drawFooter(page: Int) {
                let linePath = UIBezierPath()
                linePath.move(to: CGPoint(x: marginX, y: 804))
                linePath.addLine(to: CGPoint(x: pageWidth - marginX, y: 804))
                UIColor(red: 226/255, green: 232/255, blue: 240/255, alpha: 1).setStroke()
                linePath.lineWidth = 0.8
                linePath.stroke()

                let leftAttrs: [NSAttributedString.Key: Any] = [
                    .font: UIFont.italicSystemFont(ofSize: 8.5),
                    .foregroundColor: UIColor(red: 148/255, green: 163/255, blue: 184/255, alpha: 1)
                ]
                "Báo cáo được tạo tự động bởi Sổ Chi Tiêu • Bảo mật tài chính cá nhân"
                    .draw(at: CGPoint(x: marginX, y: 810), withAttributes: leftAttrs)

                let rightStyle = NSMutableParagraphStyle()
                rightStyle.alignment = .right
                let rightAttrs: [NSAttributedString.Key: Any] = [
                    .font: UIFont.boldSystemFont(ofSize: 8.5),
                    .foregroundColor: UIColor(red: 100/255, green: 116/255, blue: 139/255, alpha: 1),
                    .paragraphStyle: rightStyle
                ]
                "Trang \(page)".draw(in: CGRect(x: marginX, y: 810, width: contentWidth, height: 14), withAttributes: rightAttrs)
            }

            func startFirstPage() {
                ctx.beginPage()
                UIColor.white.setFill()
                ctx.fill(bounds)

                UIColor(red: 15/255, green: 118/255, blue: 110/255, alpha: 1).setFill()
                ctx.fill(CGRect(x: 0, y: 0, width: pageWidth, height: 92))

                let titleAttrs: [NSAttributedString.Key: Any] = [
                    .font: UIFont.boldSystemFont(ofSize: 18),
                    .foregroundColor: UIColor.white
                ]
                title.draw(in: CGRect(x: marginX, y: 22, width: contentWidth, height: 26), withAttributes: titleAttrs)

                let subAttrs: [NSAttributedString.Key: Any] = [
                    .font: UIFont.systemFont(ofSize: 10),
                    .foregroundColor: UIColor.white.withAlphaComponent(0.92)
                ]
                fullSubtitle.draw(in: CGRect(x: marginX, y: 54, width: contentWidth, height: 20), withAttributes: subAttrs)

                currentY = 108
            }

            func startContinuationPage() {
                drawFooter(page: pageNum)
                pageNum += 1
                ctx.beginPage()
                UIColor.white.setFill()
                ctx.fill(bounds)

                UIColor(red: 15/255, green: 118/255, blue: 110/255, alpha: 1).setFill()
                ctx.fill(CGRect(x: 0, y: 0, width: pageWidth, height: 44))

                let titleAttrs: [NSAttributedString.Key: Any] = [
                    .font: UIFont.boldSystemFont(ofSize: 11),
                    .foregroundColor: UIColor.white
                ]
                title.draw(in: CGRect(x: marginX, y: 15, width: 380, height: 18), withAttributes: titleAttrs)

                let rightStyle = NSMutableParagraphStyle()
                rightStyle.alignment = .right
                let pageAttrs: [NSAttributedString.Key: Any] = [
                    .font: UIFont.systemFont(ofSize: 9.5),
                    .foregroundColor: UIColor.white,
                    .paragraphStyle: rightStyle
                ]
                "Trang \(pageNum)".draw(in: CGRect(x: marginX, y: 15, width: contentWidth, height: 18), withAttributes: pageAttrs)
                currentY = contentTopContinuation
            }

            func ensureSpace(_ needed: CGFloat, onPageStarted: (() -> Void)? = nil) {
                if currentY + needed > contentBottom {
                    startContinuationPage()
                    onPageStarted?()
                }
            }

            startFirstPage()

            // KPI Cards
            let cardHeight: CGFloat = 68
            let cardGap: CGFloat = 15
            let cardWidth = (contentWidth - cardGap * 2) / 3

            drawKpiCard(
                x: marginX, y: currentY, width: cardWidth, height: cardHeight,
                title: "TỔNG THU NHẬP",
                amount: IosEntityFactory.shared.formatVnd(amount: totalIncome),
                subtitle: "\(incomeList.count) khoản thu",
                accent: UIColor(red: 16/255, green: 185/255, blue: 129/255, alpha: 1)
            )
            drawKpiCard(
                x: marginX + cardWidth + cardGap, y: currentY, width: cardWidth, height: cardHeight,
                title: "TỔNG CHI TIÊU",
                amount: IosEntityFactory.shared.formatVnd(amount: totalExpense),
                subtitle: "\(expenseList.count) khoản chi",
                accent: UIColor(red: 239/255, green: 68/255, blue: 68/255, alpha: 1)
            )
            drawKpiCard(
                x: marginX + (cardWidth + cardGap) * 2, y: currentY, width: cardWidth, height: cardHeight,
                title: "SỐ DƯ RÒNG",
                amount: IosEntityFactory.shared.formatVnd(amount: netSavings),
                subtitle: "Tổng \(sortedTransactions.count) giao dịch",
                accent: netSavings >= 0
                    ? UIColor(red: 37/255, green: 99/255, blue: 235/255, alpha: 1)
                    : UIColor(red: 239/255, green: 68/255, blue: 68/255, alpha: 1)
            )
            currentY += cardHeight + 22

            var sectionIndex = 1

            func drawCategorySection(
                heading: String,
                emptyMsg: String,
                items: [IosCategoryAggregate],
                grandTotal: Double,
                totalLabel: String,
                amountColor: UIColor
            ) {
                ensureSpace(72)
                drawHeading(heading, y: currentY)
                currentY += 20

                if items.isEmpty {
                    let attrs: [NSAttributedString.Key: Any] = [
                        .font: UIFont.italicSystemFont(ofSize: 10),
                        .foregroundColor: UIColor(red: 100/255, green: 116/255, blue: 139/255, alpha: 1)
                    ]
                    emptyMsg.draw(at: CGPoint(x: marginX + 8, y: currentY), withAttributes: attrs)
                    currentY += 28
                    return
                }

                self.drawCatHeader(y: currentY, in: ctx)
                currentY += 24

                for (idx, item) in items.enumerated() {
                    let rowH: CGFloat = 22
                    ensureSpace(rowH) {
                        self.drawHeading("\(heading) (tiếp theo)", y: currentY)
                        currentY += 20
                        self.drawCatHeader(y: currentY, in: ctx)
                        currentY += 24
                    }
                    if idx % 2 == 1 {
                        UIColor(red: 248/255, green: 250/255, blue: 252/255, alpha: 1).setFill()
                        ctx.fill(CGRect(x: marginX, y: currentY, width: contentWidth, height: rowH))
                    }
                    let pct = grandTotal > 0 ? (item.amount / grandTotal) * 100.0 : 0.0
                    let nameAttrs: [NSAttributedString.Key: Any] = [
                        .font: UIFont.systemFont(ofSize: 9.5),
                        .foregroundColor: UIColor(red: 30/255, green: 41/255, blue: 59/255, alpha: 1)
                    ]
                    item.name.draw(in: CGRect(x: marginX + 10, y: currentY + 5, width: 240, height: 15), withAttributes: nameAttrs)

                    let centerStyle = NSMutableParagraphStyle()
                    centerStyle.alignment = .center
                    "\(item.count)".draw(
                        in: CGRect(x: marginX + 260, y: currentY + 5, width: 70, height: 15),
                        withAttributes: [
                            .font: UIFont.systemFont(ofSize: 9),
                            .foregroundColor: UIColor(red: 71/255, green: 85/255, blue: 105/255, alpha: 1),
                            .paragraphStyle: centerStyle
                        ]
                    )

                    let rightStyle = NSMutableParagraphStyle()
                    rightStyle.alignment = .right
                    IosEntityFactory.shared.formatVnd(amount: item.amount).draw(
                        in: CGRect(x: marginX + 335, y: currentY + 5, width: 130, height: 15),
                        withAttributes: [
                            .font: UIFont.boldSystemFont(ofSize: 9.5),
                            .foregroundColor: amountColor,
                            .paragraphStyle: rightStyle
                        ]
                    )
                    "\(IosEntityFactory.shared.formatOneDecimal(value: pct))%".draw(
                        in: CGRect(x: marginX + 470, y: currentY + 5, width: 55, height: 15),
                        withAttributes: [
                            .font: UIFont.systemFont(ofSize: 9.5),
                            .foregroundColor: UIColor(red: 51/255, green: 65/255, blue: 85/255, alpha: 1),
                            .paragraphStyle: rightStyle
                        ]
                    )

                    UIColor(red: 226/255, green: 232/255, blue: 240/255, alpha: 1).setFill()
                    ctx.fill(CGRect(x: marginX, y: currentY + rowH - 0.8, width: contentWidth, height: 0.8))
                    currentY += rowH
                }

                ensureSpace(26)
                UIColor(red: 241/255, green: 245/255, blue: 249/255, alpha: 1).setFill()
                ctx.fill(CGRect(x: marginX, y: currentY, width: contentWidth, height: 24))
                totalLabel.draw(
                    at: CGPoint(x: marginX + 10, y: currentY + 6),
                    withAttributes: [.font: UIFont.boldSystemFont(ofSize: 9.5), .foregroundColor: UIColor(red: 15/255, green: 23/255, blue: 42/255, alpha: 1)]
                )
                let rightStyle = NSMutableParagraphStyle()
                rightStyle.alignment = .right
                IosEntityFactory.shared.formatVnd(amount: grandTotal).draw(
                    in: CGRect(x: marginX + 335, y: currentY + 6, width: 130, height: 15),
                    withAttributes: [.font: UIFont.boldSystemFont(ofSize: 9.5), .foregroundColor: amountColor, .paragraphStyle: rightStyle]
                )
                "100.0%".draw(
                    in: CGRect(x: marginX + 470, y: currentY + 6, width: 55, height: 15),
                    withAttributes: [.font: UIFont.boldSystemFont(ofSize: 9.5), .foregroundColor: UIColor(red: 51/255, green: 65/255, blue: 85/255, alpha: 1), .paragraphStyle: rightStyle]
                )
                currentY += 38
            }

            drawCategorySection(
                heading: "\(sectionIndex). Phân bổ chi tiêu theo danh mục (\(expenseCategories.count) danh mục)",
                emptyMsg: "Chưa có khoản chi tiêu nào trong kỳ báo cáo này.",
                items: expenseCategories,
                grandTotal: totalExpense,
                totalLabel: "Tổng chi tiêu",
                amountColor: UIColor(red: 220/255, green: 38/255, blue: 38/255, alpha: 1)
            )
            sectionIndex += 1

            if !incomeCategories.isEmpty {
                drawCategorySection(
                    heading: "\(sectionIndex). Phân bổ thu nhập theo danh mục (\(incomeCategories.count) danh mục)",
                    emptyMsg: "",
                    items: incomeCategories,
                    grandTotal: totalIncome,
                    totalLabel: "Tổng thu nhập",
                    amountColor: UIColor(red: 5/255, green: 150/255, blue: 105/255, alpha: 1)
                )
                sectionIndex += 1
            }

            // Detailed Transactions
            let txHeading = "\(sectionIndex). Chi tiết toàn bộ giao dịch (\(sortedTransactions.count) khoản)"
            ensureSpace(115)
            drawHeading(txHeading, y: currentY)
            currentY += 20

            if sortedTransactions.isEmpty {
                "Không có giao dịch nào trong khoảng thời gian đã chọn.".draw(
                    at: CGPoint(x: marginX + 8, y: currentY),
                    withAttributes: [
                        .font: UIFont.italicSystemFont(ofSize: 10),
                        .foregroundColor: UIColor(red: 100/255, green: 116/255, blue: 139/255, alpha: 1)
                    ]
                )
            } else {
                self.drawTxHeader(y: currentY, in: ctx)
                currentY += 24

                for (idx, item) in sortedTransactions.enumerated() {
                    let catText = item.categoryName.isEmpty ? "Khác" : item.categoryName
                    let cleanNote = item.note.trimmingCharacters(in: .whitespacesAndNewlines)
                    let walletText = item.wallet.isEmpty ? "Tiền mặt" : item.wallet
                    let noteBody = cleanNote.isEmpty ? "Ví: \(walletText)" : "\(cleanNote)\nVí: \(walletText)"

                    let catRect = (catText as NSString).boundingRect(
                        with: CGSize(width: 104, height: 60),
                        options: [.usesLineFragmentOrigin],
                        attributes: [.font: UIFont.boldSystemFont(ofSize: 9)],
                        context: nil
                    )
                    let noteRect = (noteBody as NSString).boundingRect(
                        with: CGSize(width: 212, height: 90),
                        options: [.usesLineFragmentOrigin],
                        attributes: [.font: UIFont.systemFont(ofSize: 8.5)],
                        context: nil
                    )
                    let rowH = max(24, ceil(catRect.height), ceil(noteRect.height)) + 10

                    ensureSpace(rowH) {
                        self.drawHeading("\(txHeading) (tiếp theo)", y: currentY)
                        currentY += 20
                        self.drawTxHeader(y: currentY, in: ctx)
                        currentY += 24
                    }

                    if idx % 2 == 1 {
                        UIColor(red: 248/255, green: 250/255, blue: 252/255, alpha: 1).setFill()
                        ctx.fill(CGRect(x: marginX, y: currentY, width: contentWidth, height: rowH))
                    }

                    IosEntityFactory.shared.formatDate(timestamp: item.date).draw(
                        at: CGPoint(x: marginX + 8, y: currentY + 5),
                        withAttributes: [.font: UIFont.systemFont(ofSize: 8.5), .foregroundColor: UIColor(red: 30/255, green: 41/255, blue: 59/255, alpha: 1)]
                    )
                    IosEntityFactory.shared.formatTime(timestamp: item.date).draw(
                        at: CGPoint(x: marginX + 8, y: currentY + 16),
                        withAttributes: [.font: UIFont.systemFont(ofSize: 7.5), .foregroundColor: UIColor(red: 100/255, green: 116/255, blue: 139/255, alpha: 1)]
                    )

                    catText.draw(
                        in: CGRect(x: marginX + 76, y: currentY + 5, width: 104, height: rowH - 8),
                        withAttributes: [.font: UIFont.boldSystemFont(ofSize: 9), .foregroundColor: UIColor(red: 30/255, green: 41/255, blue: 59/255, alpha: 1)]
                    )
                    noteBody.draw(
                        in: CGRect(x: marginX + 188, y: currentY + 5, width: 212, height: rowH - 8),
                        withAttributes: [.font: UIFont.systemFont(ofSize: 8.5), .foregroundColor: UIColor(red: 51/255, green: 65/255, blue: 85/255, alpha: 1)]
                    )

                    let isIncome = IosEntityFactory.shared.transactionTypeName(tx: item) == "INCOME"
                    let amountStr = (isIncome ? "+" : "-") + IosEntityFactory.shared.formatVnd(amount: item.amount)
                    let rightStyle = NSMutableParagraphStyle()
                    rightStyle.alignment = .right
                    amountStr.draw(
                        in: CGRect(x: marginX + 404, y: currentY + 6, width: contentWidth - 412, height: 18),
                        withAttributes: [
                            .font: UIFont.boldSystemFont(ofSize: 9.5),
                            .foregroundColor: isIncome
                                ? UIColor(red: 5/255, green: 150/255, blue: 105/255, alpha: 1)
                                : UIColor(red: 220/255, green: 38/255, blue: 38/255, alpha: 1),
                            .paragraphStyle: rightStyle
                        ]
                    )

                    UIColor(red: 226/255, green: 232/255, blue: 240/255, alpha: 1).setFill()
                    ctx.fill(CGRect(x: marginX, y: currentY + rowH - 0.7, width: contentWidth, height: 0.7))
                    currentY += rowH
                }

                currentY += 14
                ensureSpace(64)
                let boxRect = CGRect(x: marginX, y: currentY, width: contentWidth, height: 56)
                let rounded = UIBezierPath(roundedRect: boxRect, cornerRadius: 8)
                UIColor(red: 240/255, green: 253/255, blue: 250/255, alpha: 1).setFill()
                rounded.fill()
                UIColor(red: 15/255, green: 118/255, blue: 110/255, alpha: 1).setStroke()
                rounded.lineWidth = 1
                rounded.stroke()

                "TỔNG KẾT KỲ BÁO CÁO (\(sortedTransactions.count) giao dịch)".draw(
                    at: CGPoint(x: marginX + 14, y: currentY + 10),
                    withAttributes: [.font: UIFont.boldSystemFont(ofSize: 9.5), .foregroundColor: UIColor(red: 15/255, green: 23/255, blue: 42/255, alpha: 1)]
                )
                "Thu: \(IosEntityFactory.shared.formatVnd(amount: totalIncome))   |   Chi: \(IosEntityFactory.shared.formatVnd(amount: totalExpense))".draw(
                    at: CGPoint(x: marginX + 14, y: currentY + 30),
                    withAttributes: [.font: UIFont.systemFont(ofSize: 8.5), .foregroundColor: UIColor(red: 71/255, green: 85/255, blue: 105/255, alpha: 1)]
                )

                let rightStyle = NSMutableParagraphStyle()
                rightStyle.alignment = .right
                "Số dư ròng".draw(
                    in: CGRect(x: marginX + 350, y: currentY + 10, width: contentWidth - 364, height: 14),
                    withAttributes: [.font: UIFont.systemFont(ofSize: 8.5), .foregroundColor: UIColor(red: 71/255, green: 85/255, blue: 105/255, alpha: 1), .paragraphStyle: rightStyle]
                )
                IosEntityFactory.shared.formatVnd(amount: netSavings).draw(
                    in: CGRect(x: marginX + 350, y: currentY + 29, width: contentWidth - 364, height: 18),
                    withAttributes: [
                        .font: UIFont.boldSystemFont(ofSize: 10),
                        .foregroundColor: netSavings >= 0
                            ? UIColor(red: 5/255, green: 150/255, blue: 105/255, alpha: 1)
                            : UIColor(red: 220/255, green: 38/255, blue: 38/255, alpha: 1),
                        .paragraphStyle: rightStyle
                    ]
                )
            }

            drawFooter(page: pageNum)
        }

        let safeFileName = fileName.replacingOccurrences(of: "/", with: "_")
        let tempUrl = FileManager.default.temporaryDirectory.appendingPathComponent(safeFileName)
        do {
            try? FileManager.default.removeItem(at: tempUrl)
            try pdfData.write(to: tempUrl, options: .atomic)
            presentShareSheet(fileUrl: tempUrl)
            return true
        } catch {
            IosFeedbackBus.shared.post(message: "Không thể tạo file PDF: \(error.localizedDescription)")
            return false
        }
    }

    func exportAndShareCsv(fileName: String, csvContent: String) -> Bool {
        let bom = Data([0xEF, 0xBB, 0xBF])
        guard let textData = csvContent.data(using: .utf8) else { return false }
        var fullData = Data()
        fullData.append(bom)
        fullData.append(textData)

        let safeFileName = fileName.replacingOccurrences(of: "/", with: "_")
        let tempUrl = FileManager.default.temporaryDirectory.appendingPathComponent(safeFileName)
        do {
            try? FileManager.default.removeItem(at: tempUrl)
            try fullData.write(to: tempUrl, options: .atomic)
            presentShareSheet(fileUrl: tempUrl)
            return true
        } catch {
            IosFeedbackBus.shared.post(message: "Không thể tạo file Excel/CSV: \(error.localizedDescription)")
            return false
        }
    }

    private func presentShareSheet(fileUrl: URL) {
        let activityVC = UIActivityViewController(activityItems: [fileUrl], applicationActivities: nil)
        UIWindowHelper.presentOnTop(
            activityVC,
            delay: 0.35,
            preferBaseWindow: true,
            configurePopover: { vc, presenter in
                if let popover = vc.popoverPresentationController {
                    popover.sourceView = presenter.view
                    popover.sourceRect = CGRect(
                        x: presenter.view.bounds.midX,
                        y: presenter.view.bounds.midY,
                        width: 0,
                        height: 0
                    )
                    popover.permittedArrowDirections = []
                }
            },
            onFailure: {
                IosFeedbackBus.shared.post(message: "Không thể mở bảng chia sẻ tệp trên iOS.")
            }
        )
    }

    private func drawHeading(_ text: String, y: CGFloat) {
        text.draw(
            in: CGRect(x: marginX, y: y, width: contentWidth, height: 18),
            withAttributes: [.font: UIFont.boldSystemFont(ofSize: 13), .foregroundColor: UIColor(red: 15/255, green: 23/255, blue: 42/255, alpha: 1)]
        )
    }

    private func drawCatHeader(y: CGFloat, in ctx: UIGraphicsPDFRendererContext) {
        UIColor(red: 226/255, green: 232/255, blue: 240/255, alpha: 1).setFill()
        ctx.fill(CGRect(x: marginX, y: y, width: contentWidth, height: 22))
        let attrs: [NSAttributedString.Key: Any] = [
            .font: UIFont.boldSystemFont(ofSize: 9.5),
            .foregroundColor: UIColor(red: 51/255, green: 65/255, blue: 85/255, alpha: 1)
        ]
        "Danh mục".draw(at: CGPoint(x: marginX + 10, y: y + 5), withAttributes: attrs)
        let centerStyle = NSMutableParagraphStyle()
        centerStyle.alignment = .center
        "Số GD".draw(in: CGRect(x: marginX + 260, y: y + 5, width: 70, height: 14), withAttributes: [.font: UIFont.boldSystemFont(ofSize: 9.5), .foregroundColor: UIColor(red: 51/255, green: 65/255, blue: 85/255, alpha: 1), .paragraphStyle: centerStyle])
        let rightStyle = NSMutableParagraphStyle()
        rightStyle.alignment = .right
        "Số tiền".draw(in: CGRect(x: marginX + 335, y: y + 5, width: 130, height: 14), withAttributes: [.font: UIFont.boldSystemFont(ofSize: 9.5), .foregroundColor: UIColor(red: 51/255, green: 65/255, blue: 85/255, alpha: 1), .paragraphStyle: rightStyle])
        "Tỷ lệ".draw(in: CGRect(x: marginX + 470, y: y + 5, width: 55, height: 14), withAttributes: [.font: UIFont.boldSystemFont(ofSize: 9.5), .foregroundColor: UIColor(red: 51/255, green: 65/255, blue: 85/255, alpha: 1), .paragraphStyle: rightStyle])
    }

    private func drawTxHeader(y: CGFloat, in ctx: UIGraphicsPDFRendererContext) {
        UIColor(red: 226/255, green: 232/255, blue: 240/255, alpha: 1).setFill()
        ctx.fill(CGRect(x: marginX, y: y, width: contentWidth, height: 22))
        let attrs: [NSAttributedString.Key: Any] = [
            .font: UIFont.boldSystemFont(ofSize: 9.5),
            .foregroundColor: UIColor(red: 51/255, green: 65/255, blue: 85/255, alpha: 1)
        ]
        "Ngày".draw(at: CGPoint(x: marginX + 8, y: y + 5), withAttributes: attrs)
        "Danh mục".draw(at: CGPoint(x: marginX + 76, y: y + 5), withAttributes: attrs)
        "Ghi chú / Ví".draw(at: CGPoint(x: marginX + 188, y: y + 5), withAttributes: attrs)
        let rightStyle = NSMutableParagraphStyle()
        rightStyle.alignment = .right
        "Số tiền".draw(in: CGRect(x: marginX + 404, y: y + 5, width: contentWidth - 412, height: 14), withAttributes: [.font: UIFont.boldSystemFont(ofSize: 9.5), .foregroundColor: UIColor(red: 51/255, green: 65/255, blue: 85/255, alpha: 1), .paragraphStyle: rightStyle])
    }

    private func drawKpiCard(x: CGFloat, y: CGFloat, width: CGFloat, height: CGFloat, title: String, amount: String, subtitle: String, accent: UIColor) {
        let rect = CGRect(x: x, y: y, width: width, height: height)
        let path = UIBezierPath(roundedRect: rect, cornerRadius: 8)
        UIColor.white.setFill()
        path.fill()
        UIColor(red: 226/255, green: 232/255, blue: 240/255, alpha: 1).setStroke()
        path.lineWidth = 1
        path.stroke()

        let accentPath = UIBezierPath(roundedRect: CGRect(x: x, y: y, width: 4, height: height), cornerRadius: 2)
        accent.setFill()
        accentPath.fill()

        title.draw(at: CGPoint(x: x + 11, y: y + 9), withAttributes: [.font: UIFont.boldSystemFont(ofSize: 8), .foregroundColor: UIColor(red: 100/255, green: 116/255, blue: 139/255, alpha: 1)])
        amount.draw(in: CGRect(x: x + 11, y: y + 26, width: width - 18, height: 18), withAttributes: [.font: UIFont.boldSystemFont(ofSize: 11.5), .foregroundColor: accent])
        subtitle.draw(at: CGPoint(x: x + 11, y: y + 48), withAttributes: [.font: UIFont.systemFont(ofSize: 7.5), .foregroundColor: UIColor(red: 100/255, green: 116/255, blue: 139/255, alpha: 1)])
    }
}
