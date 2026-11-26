import Foundation
import FirebaseAuth
import FirebaseFirestore
import Shared

final class SwiftFirestoreBridge: NSObject, IosFirestoreDelegate {
    private lazy var db: Firestore = {
        let dbId = IosEntityFactory.shared.firestoreDatabaseId()
        return dbId.isEmpty ? Firestore.firestore() : Firestore.firestore(database: dbId)
    }()

    private func requireUid(_ expectedUserId: String) throws -> String {
        guard let uid = Auth.auth().currentUser?.uid else {
            throw NSError(
                domain: "FirestoreSync",
                code: 401,
                userInfo: [NSLocalizedDescriptionKey: "Vui lòng đăng nhập bằng Google để đồng bộ dữ liệu."]
            )
        }
        if uid != expectedUserId {
            throw NSError(
                domain: "FirestoreSync",
                code: 403,
                userInfo: [NSLocalizedDescriptionKey: "Tài khoản Google đã thay đổi."]
            )
        }
        return uid
    }

    private func epochMillis(from value: Any?, fallback: Int64 = 0) -> Int64 {
        if let ts = value as? Timestamp {
            return Int64(ts.dateValue().timeIntervalSince1970 * 1000.0)
        }
        if let num = value as? NSNumber {
            return num.int64Value
        }
        return fallback
    }

    private func int64Value(_ value: Any?, fallback: Int64) -> Int64 {
        if let num = value as? NSNumber {
            return num.int64Value
        }
        return fallback
    }

    private func doubleValue(_ value: Any?, fallback: Double = 0.0) -> Double {
        if let num = value as? NSNumber {
            return num.doubleValue
        }
        return fallback
    }

    private func sanitized(_ raw: String) -> String {
        let allowed = CharacterSet(charactersIn: "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789_-")
        let mapped = raw.unicodeScalars.map { allowed.contains($0) ? Character($0) : "_" }
        let cleaned = String(String(mapped).prefix(128))
        return cleaned.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? "doc_\(UUID().uuidString)" : cleaned
    }

    private func mapLedger(docId: String, data: [String: Any]) -> LedgerEntity {
        let clientUpdatedAt = int64Value(data["clientUpdatedAt"], fallback: 0)
        let nowMs = Int64(Date().timeIntervalSince1970 * 1000.0)
        let createdMs = epochMillis(from: data["createdAt"], fallback: clientUpdatedAt > 0 ? clientUpdatedAt : nowMs)
        let updatedMs = clientUpdatedAt > 0
            ? clientUpdatedAt
            : epochMillis(from: data["updatedAt"], fallback: nowMs)

        return IosEntityFactory.shared.createLedger(
            id: docId,
            name: (data["name"] as? String) ?? "Sổ chi tiêu",
            desc: (data["description"] as? String) ?? "",
            iconName: (data["iconName"] as? String) ?? "AccountBalanceWallet",
            color: int64Value(data["color"], fallback: 0xFF059669),
            isDefault: (data["defaultLedger"] as? Bool) ?? false,
            createdAt: createdMs,
            updatedAt: updatedMs
        )
    }

    private func mapCategory(docId: String, data: [String: Any]) -> CategoryEntity {
        let clientUpdatedAt = int64Value(data["clientUpdatedAt"], fallback: 0)
        let nowMs = Int64(Date().timeIntervalSince1970 * 1000.0)
        let createdMs = clientUpdatedAt > 0
            ? clientUpdatedAt
            : epochMillis(from: data["createdAt"], fallback: nowMs)

        return IosEntityFactory.shared.createCategory(
            id: docId,
            name: (data["name"] as? String) ?? "Khác",
            iconName: (data["iconName"] as? String) ?? "Category",
            color: int64Value(data["color"], fallback: 0xFF0F766E),
            typeName: (data["type"] as? String) ?? "EXPENSE",
            budgetLimit: doubleValue(data["budgetLimit"], fallback: 0.0),
            isDefault: (data["defaultCategory"] as? Bool) ?? false,
            sortOrder: Int32(int64Value(data["sortOrder"], fallback: 0)),
            createdAt: createdMs
        )
    }

    private func mapBudget(data: [String: Any]) -> CategoryBudgetEntity {
        let clientUpdatedAt = int64Value(data["clientUpdatedAt"], fallback: 0)
        let nowMs = Int64(Date().timeIntervalSince1970 * 1000.0)
        let updatedMs = clientUpdatedAt > 0
            ? clientUpdatedAt
            : epochMillis(from: data["updatedAt"], fallback: nowMs)

        return IosEntityFactory.shared.createBudget(
            ledgerId: (data["ledgerId"] as? String) ?? "default_personal",
            categoryId: (data["categoryId"] as? String) ?? "",
            categoryName: (data["categoryName"] as? String) ?? "Danh mục",
            monthlyLimit: doubleValue(data["monthlyLimit"], fallback: 0.0),
            month: Int32(int64Value(data["month"], fallback: 1)),
            year: Int32(int64Value(data["year"], fallback: 2026)),
            updatedAt: updatedMs
        )
    }

    private func mapTransaction(docId: String, data: [String: Any]) -> TransactionEntity {
        let clientUpdatedAt = int64Value(data["clientUpdatedAt"], fallback: 0)
        let nowMs = Int64(Date().timeIntervalSince1970 * 1000.0)
        let updatedMs = clientUpdatedAt > 0
            ? clientUpdatedAt
            : epochMillis(from: data["updatedAt"], fallback: nowMs)

        return IosEntityFactory.shared.createTransaction(
            uuid: docId,
            ledgerId: (data["ledgerId"] as? String) ?? "default_personal",
            typeName: (data["type"] as? String) ?? "EXPENSE",
            amount: doubleValue(data["amount"], fallback: 0.0),
            categoryId: (data["categoryId"] as? String) ?? "other_expense",
            categoryName: (data["categoryName"] as? String) ?? "Khác",
            categoryIcon: (data["categoryIcon"] as? String) ?? "MoreHoriz",
            categoryColor: int64Value(data["categoryColor"], fallback: 0xFF64748B),
            date: int64Value(data["date"], fallback: 0),
            note: (data["note"] as? String) ?? "",
            wallet: (data["wallet"] as? String) ?? "Tiền mặt",
            invoiceUri: data["invoiceUri"] as? String,
            updatedAt: updatedMs,
            isDeleted: (data["deleted"] as? Bool) ?? false
        )
    }

    func ensureUserProfile(
        uid: String,
        displayName: String,
        email: String,
        photoUrl: String?,
        onComplete: @escaping (String?) -> Void
    ) {
        do {
            _ = try requireUid(uid)
        } catch {
            onComplete(error.localizedDescription)
            return
        }

        let docRef = db.collection("users").document(uid)
        let trimmedName = displayName.trimmingCharacters(in: .whitespacesAndNewlines)
        let resolvedName = String((trimmedName.isEmpty ? "Người dùng" : trimmedName).prefix(100))
        let trimmedEmail = String(email.trimmingCharacters(in: .whitespacesAndNewlines).prefix(200))
        let cleanPhoto = photoUrl?.trimmingCharacters(in: .whitespacesAndNewlines)
        let validPhoto = (cleanPhoto?.isEmpty == false) ? String(cleanPhoto!.prefix(500)) : nil

        docRef.getDocument { snapshot, error in
            if let error = error {
                onComplete(error.localizedDescription)
                return
            }
            if snapshot?.exists == true {
                var updates: [String: Any] = [
                    "displayName": resolvedName,
                    "updatedAt": FieldValue.serverTimestamp()
                ]
                if !trimmedEmail.isEmpty { updates["email"] = trimmedEmail }
                if let validPhoto = validPhoto {
                    updates["photoUrl"] = validPhoto
                } else {
                    updates["photoUrl"] = FieldValue.delete()
                }
                docRef.updateData(updates) { err in
                    onComplete(err?.localizedDescription)
                }
            } else {
                var payload: [String: Any] = [
                    "userId": uid,
                    "displayName": resolvedName,
                    "createdAt": FieldValue.serverTimestamp(),
                    "updatedAt": FieldValue.serverTimestamp()
                ]
                if !trimmedEmail.isEmpty { payload["email"] = trimmedEmail }
                if let validPhoto = validPhoto { payload["photoUrl"] = validPhoto }
                docRef.setData(payload) { err in
                    onComplete(err?.localizedDescription)
                }
            }
        }
    }

    func observeLedgers(
        userId: String,
        onData: @escaping ([LedgerEntity]) -> Void,
        onError: @escaping (String) -> Void
    ) -> () -> Void {
        let reg = db.collection("users").document(userId).collection("ledgers")
            .addSnapshotListener { [weak self] snapshot, error in
                if let error = error {
                    onError(error.localizedDescription)
                    return
                }
                guard let self = self, let docs = snapshot?.documents else { return }
                let items = docs.map { self.mapLedger(docId: $0.documentID, data: $0.data(with: .estimate)) }
                onData(items)
            }
        return { reg.remove() }
    }

    func observeCategories(
        userId: String,
        onData: @escaping ([CategoryEntity]) -> Void,
        onError: @escaping (String) -> Void
    ) -> () -> Void {
        let reg = db.collection("users").document(userId).collection("categories")
            .addSnapshotListener { [weak self] snapshot, error in
                if let error = error {
                    onError(error.localizedDescription)
                    return
                }
                guard let self = self, let docs = snapshot?.documents else { return }
                let items = docs.map { self.mapCategory(docId: $0.documentID, data: $0.data(with: .estimate)) }
                onData(items)
            }
        return { reg.remove() }
    }

    func observeBudgets(
        userId: String,
        onData: @escaping ([CategoryBudgetEntity]) -> Void,
        onError: @escaping (String) -> Void
    ) -> () -> Void {
        let reg = db.collection("users").document(userId).collection("budgets")
            .addSnapshotListener { [weak self] snapshot, error in
                if let error = error {
                    onError(error.localizedDescription)
                    return
                }
                guard let self = self, let docs = snapshot?.documents else { return }
                let items = docs.map { self.mapBudget(data: $0.data(with: .estimate)) }
                onData(items)
            }
        return { reg.remove() }
    }

    func observeTransactions(
        userId: String,
        onData: @escaping ([TransactionEntity]) -> Void,
        onError: @escaping (String) -> Void
    ) -> () -> Void {
        let reg = db.collection("users").document(userId).collection("transactions")
            .addSnapshotListener { [weak self] snapshot, error in
                if let error = error {
                    onError(error.localizedDescription)
                    return
                }
                guard let self = self, let docs = snapshot?.documents else { return }
                let items = docs.map { self.mapTransaction(docId: $0.documentID, data: $0.data(with: .estimate)) }
                onData(items)
            }
        return { reg.remove() }
    }

    func fetchLedgers(
        userId: String,
        onSuccess: @escaping ([LedgerEntity]) -> Void,
        onError: @escaping (String) -> Void
    ) {
        db.collection("users").document(userId).collection("ledgers").getDocuments { [weak self] snapshot, error in
            if let error = error {
                onError(error.localizedDescription)
                return
            }
            guard let self = self, let docs = snapshot?.documents else {
                onSuccess([])
                return
            }
            onSuccess(docs.map { self.mapLedger(docId: $0.documentID, data: $0.data(with: .estimate)) })
        }
    }

    func fetchCategories(
        userId: String,
        onSuccess: @escaping ([CategoryEntity]) -> Void,
        onError: @escaping (String) -> Void
    ) {
        db.collection("users").document(userId).collection("categories").getDocuments { [weak self] snapshot, error in
            if let error = error {
                onError(error.localizedDescription)
                return
            }
            guard let self = self, let docs = snapshot?.documents else {
                onSuccess([])
                return
            }
            onSuccess(docs.map { self.mapCategory(docId: $0.documentID, data: $0.data(with: .estimate)) })
        }
    }

    func fetchBudgets(
        userId: String,
        onSuccess: @escaping ([CategoryBudgetEntity]) -> Void,
        onError: @escaping (String) -> Void
    ) {
        db.collection("users").document(userId).collection("budgets").getDocuments { [weak self] snapshot, error in
            if let error = error {
                onError(error.localizedDescription)
                return
            }
            guard let self = self, let docs = snapshot?.documents else {
                onSuccess([])
                return
            }
            onSuccess(docs.map { self.mapBudget(data: $0.data(with: .estimate)) })
        }
    }

    func fetchTransactions(
        userId: String,
        onSuccess: @escaping ([TransactionEntity]) -> Void,
        onError: @escaping (String) -> Void
    ) {
        db.collection("users").document(userId).collection("transactions").getDocuments { [weak self] snapshot, error in
            if let error = error {
                onError(error.localizedDescription)
                return
            }
            guard let self = self, let docs = snapshot?.documents else {
                onSuccess([])
                return
            }
            onSuccess(docs.map { self.mapTransaction(docId: $0.documentID, data: $0.data(with: .estimate)) })
        }
    }

    func pushLedger(userId: String, docId: String, ledger: LedgerEntity, onComplete: @escaping (String?) -> Void) {
        let docRef = db.collection("users").document(userId).collection("ledgers").document(docId)
        let rawName = ledger.name.trimmingCharacters(in: .whitespacesAndNewlines)
        let safeName = String((rawName.isEmpty ? "Sổ chi tiêu" : rawName).prefix(80))
        let safeDesc = String(IosEntityFactory.shared.ledgerDesc(ledger: ledger).trimmingCharacters(in: .whitespacesAndNewlines).prefix(200))
        let safeIcon = String((ledger.iconName.isEmpty ? "AccountBalanceWallet" : ledger.iconName).prefix(50))

        docRef.getDocument { snapshot, error in
            if let error = error {
                onComplete(error.localizedDescription)
                return
            }
            if snapshot?.exists == true {
                let updateData: [String: Any] = [
                    "name": safeName,
                    "description": safeDesc,
                    "iconName": safeIcon,
                    "color": NSNumber(value: ledger.color),
                    "defaultLedger": ledger.isDefault,
                    "clientUpdatedAt": NSNumber(value: max(0, ledger.updatedAt)),
                    "updatedAt": FieldValue.serverTimestamp()
                ]
                docRef.updateData(updateData) { err in onComplete(err?.localizedDescription) }
            } else {
                let createData: [String: Any] = [
                    "userId": userId,
                    "name": safeName,
                    "description": safeDesc,
                    "iconName": safeIcon,
                    "color": NSNumber(value: ledger.color),
                    "defaultLedger": ledger.isDefault,
                    "clientUpdatedAt": NSNumber(value: max(0, ledger.updatedAt)),
                    "createdAt": FieldValue.serverTimestamp(),
                    "updatedAt": FieldValue.serverTimestamp()
                ]
                docRef.setData(createData) { err in onComplete(err?.localizedDescription) }
            }
        }
    }

    func deleteLedgerRemote(userId: String, docId: String, onComplete: @escaping (String?) -> Void) {
        db.collection("users").document(userId).collection("ledgers").document(docId).delete { err in
            onComplete(err?.localizedDescription)
        }
    }

    func pushCategory(userId: String, docId: String, category: CategoryEntity, updatedAtMs: Int64, onComplete: @escaping (String?) -> Void) {
        let docRef = db.collection("users").document(userId).collection("categories").document(docId)
        let rawName = category.name.trimmingCharacters(in: .whitespacesAndNewlines)
        let safeName = String((rawName.isEmpty ? "Khác" : rawName).prefix(60))
        let safeIcon = String((category.iconName.isEmpty ? "Category" : category.iconName).prefix(50))
        let typeName = IosEntityFactory.shared.categoryTypeName(category: category)

        docRef.getDocument { snapshot, error in
            if let error = error {
                onComplete(error.localizedDescription)
                return
            }
            if snapshot?.exists == true {
                let updateData: [String: Any] = [
                    "name": safeName,
                    "iconName": safeIcon,
                    "color": NSNumber(value: category.color),
                    "type": typeName,
                    "budgetLimit": max(0.0, category.budgetLimit),
                    "defaultCategory": category.isDefault,
                    "sortOrder": NSNumber(value: Int64(category.sortOrder)),
                    "clientUpdatedAt": NSNumber(value: max(0, updatedAtMs)),
                    "updatedAt": FieldValue.serverTimestamp()
                ]
                docRef.updateData(updateData) { err in onComplete(err?.localizedDescription) }
            } else {
                let createData: [String: Any] = [
                    "userId": userId,
                    "name": safeName,
                    "iconName": safeIcon,
                    "color": NSNumber(value: category.color),
                    "type": typeName,
                    "budgetLimit": max(0.0, category.budgetLimit),
                    "defaultCategory": category.isDefault,
                    "sortOrder": NSNumber(value: Int64(category.sortOrder)),
                    "clientUpdatedAt": NSNumber(value: max(0, updatedAtMs)),
                    "createdAt": FieldValue.serverTimestamp(),
                    "updatedAt": FieldValue.serverTimestamp()
                ]
                docRef.setData(createData) { err in onComplete(err?.localizedDescription) }
            }
        }
    }

    func deleteCategoryRemote(userId: String, docId: String, onComplete: @escaping (String?) -> Void) {
        db.collection("users").document(userId).collection("categories").document(docId).delete { err in
            onComplete(err?.localizedDescription)
        }
    }

    func pushBudget(userId: String, docId: String, budget: CategoryBudgetEntity, onComplete: @escaping (String?) -> Void) {
        let docRef = db.collection("users").document(userId).collection("budgets").document(docId)
        let rawName = budget.categoryName.trimmingCharacters(in: .whitespacesAndNewlines)
        let safeName = String((rawName.isEmpty ? "Danh mục" : rawName).prefix(60))
        let safeMonth = min(12, max(1, Int(budget.month)))
        let safeYear = min(2100, max(2000, Int(budget.year)))

        docRef.getDocument { [weak self] snapshot, error in
            guard let self = self else { return }
            if let error = error {
                onComplete(error.localizedDescription)
                return
            }
            if snapshot?.exists == true {
                let updateData: [String: Any] = [
                    "ledgerId": self.sanitized(budget.ledgerId),
                    "categoryId": self.sanitized(budget.categoryId),
                    "categoryName": safeName,
                    "monthlyLimit": max(0.0, budget.monthlyLimit),
                    "month": NSNumber(value: Int64(safeMonth)),
                    "year": NSNumber(value: Int64(safeYear)),
                    "clientUpdatedAt": NSNumber(value: max(0, budget.updatedAt)),
                    "updatedAt": FieldValue.serverTimestamp()
                ]
                docRef.updateData(updateData) { err in onComplete(err?.localizedDescription) }
            } else {
                let createData: [String: Any] = [
                    "userId": userId,
                    "ledgerId": self.sanitized(budget.ledgerId),
                    "categoryId": self.sanitized(budget.categoryId),
                    "categoryName": safeName,
                    "monthlyLimit": max(0.0, budget.monthlyLimit),
                    "month": NSNumber(value: Int64(safeMonth)),
                    "year": NSNumber(value: Int64(safeYear)),
                    "clientUpdatedAt": NSNumber(value: max(0, budget.updatedAt)),
                    "createdAt": FieldValue.serverTimestamp(),
                    "updatedAt": FieldValue.serverTimestamp()
                ]
                docRef.setData(createData) { err in onComplete(err?.localizedDescription) }
            }
        }
    }

    func deleteBudgetRemote(userId: String, docId: String, onComplete: @escaping (String?) -> Void) {
        db.collection("users").document(userId).collection("budgets").document(docId).delete { err in
            onComplete(err?.localizedDescription)
        }
    }

    func pushTransaction(userId: String, docId: String, tx: TransactionEntity, onComplete: @escaping (String?) -> Void) {
        let docRef = db.collection("users").document(userId).collection("transactions").document(docId)
        let typeName = IosEntityFactory.shared.transactionTypeName(tx: tx)
        let rawCatName = tx.categoryName.trimmingCharacters(in: .whitespacesAndNewlines)
        let safeCatName = String((rawCatName.isEmpty ? "Khác" : rawCatName).prefix(60))
        let safeIcon = String((tx.categoryIcon.isEmpty ? "MoreHoriz" : tx.categoryIcon).prefix(50))
        let safeNote = String(tx.note.prefix(500))
        let rawWallet = tx.wallet.trimmingCharacters(in: .whitespacesAndNewlines)
        let safeWallet = String((rawWallet.isEmpty ? "Tiền mặt" : rawWallet).prefix(60))
        let cleanInvoice = tx.invoiceUri?.trimmingCharacters(in: .whitespacesAndNewlines)
        let validInvoice = (cleanInvoice?.isEmpty == false) ? String(cleanInvoice!.prefix(500)) : nil

        docRef.getDocument { [weak self] snapshot, error in
            guard let self = self else { return }
            if let error = error {
                onComplete(error.localizedDescription)
                return
            }
            if snapshot?.exists == true {
                var updateData: [String: Any] = [
                    "ledgerId": self.sanitized(tx.ledgerId),
                    "type": typeName,
                    "amount": max(0.0, tx.amount),
                    "categoryId": self.sanitized(tx.categoryId),
                    "categoryName": safeCatName,
                    "categoryIcon": safeIcon,
                    "categoryColor": NSNumber(value: tx.categoryColor),
                    "date": NSNumber(value: max(0, tx.date)),
                    "note": safeNote,
                    "wallet": safeWallet,
                    "deleted": tx.isDeleted,
                    "clientUpdatedAt": NSNumber(value: max(0, tx.updatedAt)),
                    "updatedAt": FieldValue.serverTimestamp()
                ]
                if let validInvoice = validInvoice {
                    updateData["invoiceUri"] = validInvoice
                } else {
                    updateData["invoiceUri"] = FieldValue.delete()
                }
                docRef.updateData(updateData) { err in onComplete(err?.localizedDescription) }
            } else {
                var createData: [String: Any] = [
                    "userId": userId,
                    "ledgerId": self.sanitized(tx.ledgerId),
                    "type": typeName,
                    "amount": max(0.0, tx.amount),
                    "categoryId": self.sanitized(tx.categoryId),
                    "categoryName": safeCatName,
                    "categoryIcon": safeIcon,
                    "categoryColor": NSNumber(value: tx.categoryColor),
                    "date": NSNumber(value: max(0, tx.date)),
                    "note": safeNote,
                    "wallet": safeWallet,
                    "deleted": tx.isDeleted,
                    "clientUpdatedAt": NSNumber(value: max(0, tx.updatedAt)),
                    "createdAt": FieldValue.serverTimestamp(),
                    "updatedAt": FieldValue.serverTimestamp()
                ]
                if let validInvoice = validInvoice {
                    createData["invoiceUri"] = validInvoice
                }
                docRef.setData(createData) { err in onComplete(err?.localizedDescription) }
            }
        }
    }
}

final class UnconfiguredFirestoreBridge: NSObject, IosFirestoreDelegate {
    private let errMsg = "Chưa cấu hình GoogleService-Info.plist cho iOS."
    func ensureUserProfile(uid: String, displayName: String, email: String, photoUrl: String?, onComplete: @escaping (String?) -> Void) { onComplete(errMsg) }
    func observeLedgers(userId: String, onData: @escaping ([LedgerEntity]) -> Void, onError: @escaping (String) -> Void) -> () -> Void { {} }
    func observeCategories(userId: String, onData: @escaping ([CategoryEntity]) -> Void, onError: @escaping (String) -> Void) -> () -> Void { {} }
    func observeBudgets(userId: String, onData: @escaping ([CategoryBudgetEntity]) -> Void, onError: @escaping (String) -> Void) -> () -> Void { {} }
    func observeTransactions(userId: String, onData: @escaping ([TransactionEntity]) -> Void, onError: @escaping (String) -> Void) -> () -> Void { {} }
    func fetchLedgers(userId: String, onSuccess: @escaping ([LedgerEntity]) -> Void, onError: @escaping (String) -> Void) { onError(errMsg) }
    func fetchCategories(userId: String, onSuccess: @escaping ([CategoryEntity]) -> Void, onError: @escaping (String) -> Void) { onError(errMsg) }
    func fetchBudgets(userId: String, onSuccess: @escaping ([CategoryBudgetEntity]) -> Void, onError: @escaping (String) -> Void) { onError(errMsg) }
    func fetchTransactions(userId: String, onSuccess: @escaping ([TransactionEntity]) -> Void, onError: @escaping (String) -> Void) { onError(errMsg) }
    func pushLedger(userId: String, docId: String, ledger: LedgerEntity, onComplete: @escaping (String?) -> Void) { onComplete(errMsg) }
    func deleteLedgerRemote(userId: String, docId: String, onComplete: @escaping (String?) -> Void) { onComplete(errMsg) }
    func pushCategory(userId: String, docId: String, category: CategoryEntity, updatedAtMs: Int64, onComplete: @escaping (String?) -> Void) { onComplete(errMsg) }
    func deleteCategoryRemote(userId: String, docId: String, onComplete: @escaping (String?) -> Void) { onComplete(errMsg) }
    func pushBudget(userId: String, docId: String, budget: CategoryBudgetEntity, onComplete: @escaping (String?) -> Void) { onComplete(errMsg) }
    func deleteBudgetRemote(userId: String, docId: String, onComplete: @escaping (String?) -> Void) { onComplete(errMsg) }
    func pushTransaction(userId: String, docId: String, tx: TransactionEntity, onComplete: @escaping (String?) -> Void) { onComplete(errMsg) }
}
