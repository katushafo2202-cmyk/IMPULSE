package com.example.impulse

import android.Manifest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import android.content.res.ColorStateList
import android.os.Build
import android.content.pm.PackageManager
import android.text.Editable
import android.text.TextWatcher
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.CountDownTimer
import android.os.Handler
import android.os.Looper
import android.util.Patterns
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.ViewModelProvider
import com.example.impulse.data.Purchase
import com.example.impulse.data.PurchaseFilters
import com.example.impulse.databinding.ActivityMainBinding
import com.example.impulse.viewmodel.PurchaseViewModel
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var purchaseViewModel: PurchaseViewModel

    private val preferences by lazy {
        getSharedPreferences("impulse_data", MODE_PRIVATE)
    }

    private val notificationPermissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->

            if (granted) {
                showMessage("Уведомления включены")
            } else {
                showMessage("Разреши уведомления в настройках телефона")
            }
        }

    private var selectedPurchaseId: String? = null
    private var editingPurchaseId: String? = null
    private var countdownTimer: CountDownTimer? = null

    private val handler = Handler(Looper.getMainLooper())

    // Обновляем оставшееся время на карточках главного экрана.
    private val homeRefreshRunnable = object : Runnable {
        override fun run() {
            if (::binding.isInitialized &&
                binding.screenHome.visibility == View.VISIBLE
            ) {
                renderPurchases()
            }

            handler.postDelayed(this, 1000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        purchaseViewModel = ViewModelProvider(this)
            .get(PurchaseViewModel::class.java)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val systemBars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars()
            )

            view.setPadding(
                systemBars.left,
                systemBars.top,
                systemBars.right,
                systemBars.bottom
            )

            insets
        }

        setupPurchaseFilters()
        setListeners()
        setupSystemBackButton()
        val savedEmail = preferences.getString("user_email", null)

        if (!savedEmail.isNullOrBlank()) {
            showHome()
        } else {
            showWelcome()
        }
        requestNotificationPermission()

        handler.post(homeRefreshRunnable)
    }

    // ОБРАБОТЧИКИ КНОПОК

    private fun setListeners() {
        binding.btnStart.setOnClickListener {
            showLogin()
        }

        binding.btnOpenRegister.setOnClickListener {
            showRegister()
        }

        binding.btnBackWelcome.setOnClickListener {
            showWelcome()
        }

        binding.btnBackToLogin.setOnClickListener {
            showLogin()
        }

        binding.btnLogin.setOnClickListener {
            loginUser()
        }

        binding.btnRegister.setOnClickListener {
            registerUser()
        }

        binding.btnProfile.setOnClickListener {
            showProfile()
        }

        binding.btnBackProfile.setOnClickListener {
            showHome()
        }

        binding.btnProfileLogout.setOnClickListener {
            showLogoutConfirmation()
        }

        binding.btnGuestLogin.setOnClickListener {
            enterGuestMode()
        }

        binding.btnAddPurchase.setOnClickListener {
            showAddPurchase()
        }

        binding.btnCancelAdd.setOnClickListener {
            showHome()
        }

        binding.btnSavePurchase.setOnClickListener {
            savePurchase()
        }

        binding.btnBackHomeWaiting.setOnClickListener {
            countdownTimer?.cancel()
            selectedPurchaseId = null
            showHome()
        }

        binding.btnOpenDecision.setOnClickListener {
            countdownTimer?.cancel()
            showDecision()
        }

        binding.btnBackDecision.setOnClickListener {
            returnFromDecision()
        }

        binding.btnBuy.setOnClickListener {
            removeSelectedPurchase()
            showHome()
            showMessage("Покупка отмечена как совершённая")
        }

        binding.btnSkip.setOnClickListener {
            saveMoney()
        }
    }

    // СИСТЕМНАЯ КНОПКА «НАЗАД»

    private fun setupSystemBackButton() {
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    when {
                        binding.screenRegister.visibility == View.VISIBLE -> {
                            showLogin()
                        }

                        binding.screenLogin.visibility == View.VISIBLE -> {
                            showWelcome()
                        }

                        binding.screenProfile.visibility == View.VISIBLE -> {
                            showHome()
                        }

                        binding.screenAddPurchase.visibility == View.VISIBLE -> {
                            showHome()
                        }

                        binding.screenWaiting.visibility == View.VISIBLE -> {
                            countdownTimer?.cancel()
                            selectedPurchaseId = null
                            showHome()
                        }

                        binding.screenDecision.visibility == View.VISIBLE -> {
                            returnFromDecision()
                        }

                        binding.screenHome.visibility == View.VISIBLE -> {
                            finish()
                        }

                        else -> {
                            showWelcome()
                        }
                    }
                }
            }
        )
    }

    // ПЕРЕКЛЮЧЕНИЕ ЭКРАНОВ

    private fun showScreen(screen: View) {
        val screens = listOf(
            binding.screenWelcome,
            binding.screenLogin,
            binding.screenRegister,
            binding.screenHome,
            binding.screenProfile,
            binding.screenAddPurchase,
            binding.screenWaiting,
            binding.screenDecision
        )

        screens.forEach { item ->
            item.visibility = if (item == screen) {
                View.VISIBLE
            } else {
                View.GONE
            }
        }
    }

    private fun showWelcome() {
        showScreen(binding.screenWelcome)
    }

    private fun showLogin() {
        showScreen(binding.screenLogin)
    }

    private fun showRegister() {
        binding.etRegisterName.text.clear()
        binding.etRegisterEmail.text.clear()
        binding.etRegisterPassword.text.clear()
        showScreen(binding.screenRegister)
    }

    // РЕГИСТРАЦИЯ

    private fun registerUser() {
        // Переносим данные старого аккаунта, если они ещё не перенесены.
        migrateOldAccountIfNeeded()

        val name = binding.etRegisterName.text.toString().trim()
        val email = binding.etRegisterEmail.text.toString()
            .trim()
            .lowercase(Locale.ROOT)
        val password = binding.etRegisterPassword.text.toString()

        if (name.isEmpty() || email.isEmpty() || password.isEmpty()) {
            showMessage("Заполни все поля")
            return
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            showMessage("Проверь правильность почты")
            return
        }

        if (password.length < 6) {
            showMessage("Пароль должен содержать минимум 6 символов")
            return
        }

        val passwordKey = accountKey(email, "password_hash")

        if (preferences.contains(passwordKey)) {
            showMessage("Аккаунт с такой почтой уже существует")
            return
        }

        // Для каждого адреса почты создаются отдельные данные аккаунта.
        preferences.edit()
            .putString(accountKey(email, "name"), name)
            .putString(passwordKey, hashPassword(password))
            .putString("user_name", name)
            .putString("user_email", email)
            .putBoolean("is_guest", false)
            .apply()

        binding.etRegisterName.text.clear()
        binding.etRegisterEmail.text.clear()
        binding.etRegisterPassword.text.clear()

        showMessage("Регистрация прошла успешно")
        showHome()
    }

    private fun accountKey(email: String, field: String): String {
        return "account_${email.trim().lowercase(Locale.ROOT)}_$field"
    }

    // Перенос старого аккаунта в систему отдельных аккаунтов.
    private fun migrateOldAccountIfNeeded() {
        val oldEmail = preferences.getString("user_email", "")
            .orEmpty()
            .trim()
            .lowercase(Locale.ROOT)

        val oldName = preferences.getString("user_name", "").orEmpty()
        val oldHash = preferences.getString("user_password_hash", "").orEmpty()

        if (oldEmail.isEmpty() || oldHash.isEmpty()) return

        val passwordKey = accountKey(oldEmail, "password_hash")

        if (!preferences.contains(passwordKey)) {
            preferences.edit()
                .putString(accountKey(oldEmail, "name"), oldName)
                .putString(passwordKey, oldHash)
                .apply()
        }
    }

    // Гостевой режим: отдельный локальный профиль без регистрации.
    private fun enterGuestMode() {
        preferences.edit()
            .putString("user_name", "Гость")
            .putString("user_email", GUEST_EMAIL)
            .putBoolean("is_guest", true)
            .apply()

        showHome()
        showMessage("Ты вошёл как гость. Данные останутся на этом устройстве.")
    }

    // ВХОД В АККАУНТ

    private fun loginUser() {
        migrateOldAccountIfNeeded()

        val email = binding.etLoginEmail.text.toString()
            .trim()
            .lowercase(Locale.ROOT)
        val password = binding.etLoginPassword.text.toString()

        if (email.isEmpty() || password.isEmpty()) {
            showMessage("Заполни все поля")
            return
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            showMessage("Проверь правильность почты")
            return
        }

        val savedPassword = preferences.getString(
            accountKey(email, "password_hash"),
            ""
        ).orEmpty()

        val savedName = preferences.getString(
            accountKey(email, "name"),
            ""
        ).orEmpty()

        if (savedPassword.isNotEmpty() &&
            hashPassword(password) == savedPassword
        ) {
            preferences.edit()
                .putString("user_name", savedName.ifBlank {
                    email.substringBefore("@")
                })
                .putString("user_email", email)
                .putBoolean("is_guest", false)
                .apply()

            binding.etLoginPassword.text.clear()

            showMessage("Вход выполнен")
            showHome()
        } else {
            showMessage("Неверная почта или пароль")
        }
    }

    // ХЕШИРОВАНИЕ ПАРОЛЯ

    private fun hashPassword(password: String): String {
        val bytes = MessageDigest.getInstance("SHA-256")
            .digest(password.toByteArray(Charsets.UTF_8))

        return bytes.joinToString("") { byte ->
            "%02x".format(byte.toInt() and 0xff)
        }
    }

    // РАБОТА С ПОКУПКАМИ ЧЕРЕЗ VIEWMODEL И SQLITE

    private fun getPurchases(): MutableList<Purchase> {
        return purchaseViewModel.getPurchases()
    }

    private fun savePurchases(purchases: List<Purchase>) {
        purchaseViewModel.savePurchases(purchases)
    }

    private fun getSelectedPurchase(): Purchase? {
        val id = selectedPurchaseId ?: return null
        return getPurchases().firstOrNull { it.id == id }
    }

    // НАСТРОЙКА ПОИСКА, ФИЛЬТРА И СОРТИРОВКИ

    private fun setupPurchaseFilters() {
        val categories = listOf(
            "Все категории", "Одежда", "Техника", "Для дома", "Другое"
        )
        val categoryAdapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            categories
        ).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        binding.spinnerCategoryFilter.adapter = categoryAdapter

        val sortOptions = listOf(
            "По сроку", "По названию", "Сначала дешевле", "Сначала дороже"
        )
        val sortAdapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            sortOptions
        ).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        binding.spinnerSortOrder.adapter = sortAdapter

        val selectionListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                renderPurchases()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
        binding.spinnerCategoryFilter.onItemSelectedListener = selectionListener
        binding.spinnerSortOrder.onItemSelectedListener = selectionListener

        binding.etSearchPurchase.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                renderPurchases()
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })
    }

    // ГЛАВНЫЙ ЭКРАН

    private fun showHome() {
        countdownTimer?.cancel()
        showScreen(binding.screenHome)

        val name = preferences.getString("user_name", "друг")
            .orEmpty()
            .ifBlank { "друг" }

        binding.tvHomeGreeting.text = "Привет, $name!"
        binding.tvSavedMoney.text = formatMoney(
            purchaseViewModel.getSavedMoney()
        )

        // Восстанавливаем напоминания для активных покупок при открытии главного экрана.
        PurchaseReminderScheduler.scheduleAll(this, getPurchases())
        renderPurchases()
    }

    // ПРОФИЛЬ

    private fun showProfile() {
        binding.tvProfileName.text = preferences.getString("user_name", "Пользователь")
            .orEmpty().ifBlank { "Пользователь" }

        val isGuest = preferences.getBoolean("is_guest", false)
        binding.tvProfileEmail.text = if (isGuest) {
            "Гостевой режим"
        } else {
            preferences.getString("user_email", "")
                .orEmpty().ifBlank { "Почта не указана" }
        }
        binding.tvProfileSavedMoney.text = formatMoney(purchaseViewModel.getSavedMoney())
        showScreen(binding.screenProfile)
    }

    // ОТОБРАЖЕНИЕ ПОКУПОК С ПОИСКОМ, ФИЛЬТРАЦИЕЙ И СОРТИРОВКОЙ

    private fun renderPurchases() {
        binding.layoutPurchases.removeAllViews()

        val allPurchases = getPurchases()
        val purchases = PurchaseFilters.filterAndSort(
            purchases = allPurchases,
            query = binding.etSearchPurchase.text?.toString().orEmpty(),
            category = binding.spinnerCategoryFilter.selectedItem?.toString()
                ?: "Все категории",
            sort = binding.spinnerSortOrder.selectedItem?.toString() ?: "По сроку"
        )

        if (purchases.isEmpty()) {
            val emptyText = TextView(this).apply {
                text = if (allPurchases.isEmpty()) {
                    "Пока нет покупок на паузе.\nНажми «+», чтобы добавить первую."
                } else {
                    "По заданным условиям ничего не найдено."
                }
                textSize = 15f
                setTextColor(Color.parseColor("#827780"))
                setPadding(dp(18), dp(20), dp(18), dp(20))
            }
            binding.layoutPurchases.addView(emptyText)
            return
        }

        for (purchase in purchases) {
            val remainingTime = purchase.endTime - System.currentTimeMillis()

            val card = MaterialCardView(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(12) }
                radius = dp(20).toFloat()
                cardElevation = 0f
                setCardBackgroundColor(Color.WHITE)
                strokeColor = Color.parseColor("#E9DDE1")
                strokeWidth = dp(1)
            }

            val content = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(18), dp(18), dp(18), dp(18))
            }

            val nameText = TextView(this).apply {
                text = purchase.name
                textSize = 18f
                setTextColor(Color.parseColor("#29252A"))
                setTypeface(null, Typeface.BOLD)
            }
            content.addView(nameText)

            val detailsText = TextView(this).apply {
                text = "${purchase.category} • ${formatMoney(purchase.price)}"
                textSize = 14f
                setTextColor(Color.parseColor("#65545B"))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(6) }
            }
            content.addView(detailsText)

            val timerText = TextView(this).apply {
                text = if (remainingTime > 0L) {
                    "Осталось: ${formatDuration(remainingTime)}"
                } else {
                    "Время ожидания завершено"
                }
                textSize = 14f
                setTextColor(Color.parseColor("#C96F83"))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(10) }
            }
            content.addView(timerText)

            val openButton = MaterialButton(this).apply {
                text = if (remainingTime > 0L) "Посмотреть" else "Принять решение"
                isAllCaps = false
                textSize = 14f
                cornerRadius = dp(14)
                insetTop = 0
                insetBottom = 0
                backgroundTintList = ColorStateList.valueOf(Color.parseColor("#C96F83"))
                setTextColor(Color.WHITE)
                setOnClickListener {
                    selectedPurchaseId = purchase.id
                    if (purchase.endTime - System.currentTimeMillis() <= 0L) {
                        showDecision()
                    } else {
                        showWaiting()
                    }
                }
            }
            content.addView(
                openButton,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(46)
                ).apply { topMargin = dp(12) }
            )

            val actionsRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            val editButton = MaterialButton(this).apply {
                text = "Изменить"
                isAllCaps = false
                textSize = 13f
                cornerRadius = dp(12)
                insetTop = 0
                insetBottom = 0
                backgroundTintList = ColorStateList.valueOf(Color.parseColor("#F8E5EB"))
                setTextColor(Color.parseColor("#B96378"))
                setOnClickListener { showEditPurchase(purchase) }
            }
            val deleteButton = MaterialButton(this).apply {
                text = "Удалить"
                isAllCaps = false
                textSize = 13f
                cornerRadius = dp(12)
                insetTop = 0
                insetBottom = 0
                backgroundTintList = ColorStateList.valueOf(Color.parseColor("#F3F0F1"))
                setTextColor(Color.parseColor("#65545B"))
                setOnClickListener { confirmDeletePurchase(purchase) }
            }
            actionsRow.addView(
                editButton,
                LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(6) }
            )
            actionsRow.addView(
                deleteButton,
                LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginStart = dp(6) }
            )
            content.addView(
                actionsRow,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(6) }
            )

            card.addView(
                content,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
            binding.layoutPurchases.addView(card)
        }
    }

    // ОТКРЫТИЕ ПОКУПКИ ДЛЯ РЕДАКТИРОВАНИЯ

    private fun showEditPurchase(purchase: Purchase) {
        editingPurchaseId = purchase.id
        binding.etPurchaseName.setText(purchase.name)
        binding.etPurchasePrice.setText(purchase.price.toString())
        binding.etPurchaseReason.setText(purchase.reason)
        binding.radioCategory.check(
            when (purchase.category) {
                "Одежда" -> R.id.radioFashion
                "Техника" -> R.id.radioTech
                "Для дома" -> R.id.radioHome
                else -> R.id.radioOther
            }
        )
        binding.tvPurchaseFormTitle.text = "Изменить покупку"
        binding.btnSavePurchase.text = "Сохранить изменения"
        showScreen(binding.screenAddPurchase)
    }

    // ОТДЕЛЬНОЕ УДАЛЕНИЕ ПОКУПКИ

    private fun confirmDeletePurchase(purchase: Purchase) {
        AlertDialog.Builder(this)
            .setTitle("Удалить покупку?")
            .setMessage("«${purchase.name}» будет удалена из списка.")
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Удалить") { _, _ ->
                savePurchases(getPurchases().filterNot { it.id == purchase.id })
                PurchaseReminderScheduler.cancel(this, purchase.id)
                if (selectedPurchaseId == purchase.id) {
                    selectedPurchaseId = null
                    countdownTimer?.cancel()
                }
                renderPurchases()
                showMessage("Покупка удалена")
            }
            .show()
    }

    // ДОБАВЛЕНИЕ ПОКУПКИ

    private fun showAddPurchase() {
        editingPurchaseId = null
        binding.etPurchaseName.text.clear()
        binding.etPurchasePrice.text.clear()
        binding.etPurchaseReason.text.clear()
        binding.radioCategory.check(R.id.radioFashion)
        binding.tvPurchaseFormTitle.text = "Добавить покупку"
        binding.btnSavePurchase.text = "Подождать 24 часа"
        showScreen(binding.screenAddPurchase)
    }

    private fun savePurchase() {
        val name = binding.etPurchaseName.text.toString().trim()
        val priceText = binding.etPurchasePrice.text.toString()
            .trim()
            .replace(" ", "")
            .replace("\u00A0", "")
            .replace(',', '.')
        val price = priceText.toDoubleOrNull()
        val reason = binding.etPurchaseReason.text.toString().trim()

        if (name.isEmpty() || price == null || !price.isFinite() || price <= 0.0) {
            showMessage("Введи название и правильную стоимость")
            return
        }

        val category = when (binding.radioCategory.checkedRadioButtonId) {
            R.id.radioFashion -> "Одежда"
            R.id.radioTech -> "Техника"
            R.id.radioHome -> "Для дома"
            R.id.radioOther -> "Другое"
            else -> "Другое"
        }

        val editingId = editingPurchaseId
        if (editingId != null) {
            val oldPurchase = getPurchases().firstOrNull { it.id == editingId }
            if (oldPurchase == null) {
                editingPurchaseId = null
                showMessage("Покупка не найдена. Обнови список.")
                showHome()
                return
            }

            val updatedPurchase = Purchase(
                id = oldPurchase.id,
                name = name,
                price = price,
                category = category,
                reason = reason,
                endTime = oldPurchase.endTime
            )
            val updatedList = getPurchases().map {
                if (it.id == editingId) updatedPurchase else it
            }
            savePurchases(updatedList)
            PurchaseReminderScheduler.schedule(this, updatedPurchase)
            editingPurchaseId = null
            showHome()
            showMessage("Изменения сохранены")
            return
        }

        val newPurchase = Purchase(
            id = UUID.randomUUID().toString(),
            name = name,
            price = price,
            category = category,
            reason = reason,
            endTime = System.currentTimeMillis() + 24L * 60L * 60L * 1000L
        )
        val purchases = getPurchases()
        purchases.add(newPurchase)
        savePurchases(purchases)
        PurchaseReminderScheduler.schedule(this, newPurchase)

        selectedPurchaseId = newPurchase.id
        showWaiting()
    }

    // ЭКРАН ОЖИДАНИЯ

    private fun showWaiting() {
        val purchase = getSelectedPurchase()

        if (purchase == null) {
            selectedPurchaseId = null
            showHome()
            return
        }

        binding.tvWaitingPurchase.text =
            "${purchase.name}\n" +
            "${formatMoney(purchase.price)}\n" +
            "${purchase.category}\n" +
            "Причина: ${purchase.reason.ifBlank { "Не указана" }}"

        showScreen(binding.screenWaiting)

        val remainingTime = purchase.endTime - System.currentTimeMillis()

        if (remainingTime <= 0L) {
            showDecision()
        } else {
            startTimer(remainingTime)
        }
    }

    private fun startTimer(remainingTime: Long) {
        countdownTimer?.cancel()

        countdownTimer = object : CountDownTimer(remainingTime, 1000L) {
            override fun onTick(millisUntilFinished: Long) {
                binding.tvTimer.text = formatDuration(millisUntilFinished)
            }

            override fun onFinish() {
                binding.tvTimer.text = "00:00:00"
                showDecision()
            }
        }.start()
    }

    // ЭКРАН ПРИНЯТИЯ РЕШЕНИЯ

    private fun showDecision() {
        countdownTimer?.cancel()

        val purchase = getSelectedPurchase()

        if (purchase == null) {
            selectedPurchaseId = null
            showHome()
            return
        }

        binding.tvDecisionPurchase.text =
            "${purchase.name}\n" +
            "${formatMoney(purchase.price)}\n" +
            "${purchase.category}\n" +
            "Причина: ${purchase.reason.ifBlank { "Не указана" }}"

        showScreen(binding.screenDecision)
    }

    // Возврат с экрана решения.
    // Если 24 часа ещё не прошли, возвращаемся к таймеру.
    // Если время уже закончилось, возвращаемся на главный экран.
    private fun returnFromDecision() {
        val purchase = getSelectedPurchase()

        if (purchase == null) {
            selectedPurchaseId = null
            showHome()
            return
        }

        val remainingTime = purchase.endTime - System.currentTimeMillis()

        if (remainingTime > 0L) {
            showWaiting()
        } else {
            selectedPurchaseId = null
            showHome()
        }
    }

    // ОТКАЗ ОТ ПОКУПКИ И НАКОПЛЕНИЯ

    private fun saveMoney() {
        val purchase = getSelectedPurchase()

        if (purchase == null) {
            showMessage("Покупка не найдена")
            selectedPurchaseId = null
            showHome()
            return
        }

        // Сумма сохраняется отдельно для текущего аккаунта.
        purchaseViewModel.addSavedMoney(purchase.price)

        removeSelectedPurchase()
        showHome()
        showMessage("Ты отказался от покупки. Деньги добавлены в накопления")
    }

    // УДАЛЕНИЕ ВЫБРАННОЙ ПОКУПКИ

    private fun removeSelectedPurchase() {
        val id = selectedPurchaseId ?: return

        val updatedPurchases = getPurchases().filterNot {
            it.id == id
        }

        savePurchases(updatedPurchases)
        PurchaseReminderScheduler.cancel(this, id)
        selectedPurchaseId = null
        countdownTimer?.cancel()
    }

    // ВЫХОД ИЗ АККАУНТА

    private fun showLogoutConfirmation() {
        AlertDialog.Builder(this)
            .setTitle("Выйти из аккаунта?")
            .setMessage("Покупки и накопления останутся сохранены в этом аккаунте.")
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Выйти") { _, _ ->
                logoutUser()
            }
            .show()
    }

    private fun logoutUser() {
        countdownTimer?.cancel()
        selectedPurchaseId = null

        // Удаляем только данные текущего входа.
        // Пароль, покупки и накопления аккаунта остаются на устройстве.
        preferences.edit()
            .remove("user_name")
            .remove("user_email")
            .remove("is_guest")
            .apply()

        binding.etLoginEmail.text.clear()
        binding.etLoginPassword.text.clear()
        binding.etRegisterName.text.clear()
        binding.etRegisterEmail.text.clear()
        binding.etRegisterPassword.text.clear()

        showWelcome()
        showMessage("Ты вышел из аккаунта")
    }


    // ФОРМАТИРОВАНИЕ ВРЕМЕНИ

    private fun formatDuration(time: Long): String {
        val totalSeconds = time.coerceAtLeast(0L) / 1000L

        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L

        return String.format(
            Locale.getDefault(),
            "%02d:%02d:%02d",
            hours,
            minutes,
            seconds
        )
    }

    // ФОРМАТИРОВАНИЕ СТОИМОСТИ

    private fun formatMoney(value: Double): String {
        return String.format(
            Locale.getDefault(),
            "%.0f ₽",
            value
        )
    }

    // DP В PIXELS

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    private fun requestNotificationPermission() {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {

            val permission = Manifest.permission.POST_NOTIFICATIONS

            if (ContextCompat.checkSelfPermission(
                    this,
                    permission
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(permission)
            }
        }
    }

    // СООБЩЕНИЯ

    private fun showMessage(message: String) {
        Toast.makeText(
            this,
            message,
            Toast.LENGTH_SHORT
        ).show()
    }

    override fun onDestroy() {
        countdownTimer?.cancel()
        handler.removeCallbacks(homeRefreshRunnable)
        super.onDestroy()
    }

    private companion object {
        const val GUEST_EMAIL = "guest@local.impulse"
        const val NOTIFICATION_PERMISSION_REQUEST = 1001
    }
}
