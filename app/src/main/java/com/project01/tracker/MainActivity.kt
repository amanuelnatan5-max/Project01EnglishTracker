package com.project01.tracker

import android.app.KeyguardManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.provider.Settings
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private data class Challenge(
    val day: Int,
    val pillar: String,
    val title: String,
    val type: String,
    val instructions: String,
    val material: String,
    val durationSeconds: String,
    val difficulty: String,
    val aiPersona: String,
    val aiScenario: String,
    val myRole: String,
    val objective: String,
    val opening: String,
    val steering: String,
    val privateMinutes: String,
    val publishableSegment: String,
    val weeklyDay: String
)

class MainActivity : FragmentActivity() {
    private val prefs by lazy { getSharedPreferences("project01_tracker", Context.MODE_PRIVATE) }
    private val pillars = listOf(
        "Fluency & Flow",
        "Real-World Communication",
        "Vocabulary & Grammar",
        "Pronunciation & Accent"
    )
    private val monthRanges = listOf(
        1..31, 32..59, 60..90, 91..120, 121..151, 152..181,
        182..212, 213..243, 244..273, 274..304, 305..334, 335..365
    )
    private val weeklyPrompts = listOf(
        "Tell me about yourself — 2 minutes.",
        "Describe a difficult experience — 3 minutes.",
        "What is the biggest problem facing young people today? — 3 minutes.",
        "Explain how something works — 3 minutes.",
        "Answer a random question spontaneously — 2 minutes."
    )
    private val monthlyTests = listOf(
        "Five-minute spontaneous conversation.",
        "Five-minute monologue.",
        "Two-minute story.",
        "Two-minute explanation.",
        "Pronunciation benchmark using the same passage every month.",
        "Rapid-response test: 10 questions."
    )

    private var challenges: List<Challenge> = emptyList()
    private var selectedDay = 1
    private var selectedMonth = 0
    private var selectedWeek = 1
    private var testsMode = "Weekly"
    private var page = "Today"
    private var isUnlocked = false
    private var lockOnNextStart = false
    private var authPromptShowing = false

    private lateinit var root: LinearLayout
    private lateinit var content: LinearLayout
    private lateinit var headerSummary: TextView
    private lateinit var navButtons: MutableMap<String, Button>
    private var activeContainer: LinearLayout? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = C_BG
        window.navigationBarColor = C_NAV
        selectedDay = prefs.getInt("selected_day", 1).coerceIn(1, 365)
        loadSavedPlan()
        showAppLock()
    }

    override fun onStart() {
        super.onStart()
        if (lockOnNextStart) {
            lockOnNextStart = false
            showAppLock()
        }
    }

    override fun onStop() {
        if (isUnlocked && !isChangingConfigurations) {
            isUnlocked = false
            lockOnNextStart = true
        }
        super.onStop()
    }

    private fun showAppLock() {
        isUnlocked = false
        authPromptShowing = false
        val keyguard = getSystemService(KEYGUARD_SERVICE) as KeyguardManager
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        if (!keyguard.isDeviceSecure ||
            BiometricManager.from(this).canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
            showLockSetupMessage()
            return
        }
        val lockScreen = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(28), dp(28), dp(28), dp(28))
            setBackgroundColor(C_BG)
        }
        lockScreen.addView(label("P1", 34, C_ACCENT, true).apply { gravity = Gravity.CENTER })
        lockScreen.addView(label("Project 01 English", 22, C_TEXT, true).apply { gravity = Gravity.CENTER })
        lockScreen.addView(label("Authenticate to open your tracker.", 13, C_MUTED).apply { gravity = Gravity.CENTER })
        setContentView(lockScreen)
        lockScreen.postDelayed({ launchSystemAuthentication() }, 350)
    }

    private fun launchSystemAuthentication() {
        if (authPromptShowing || isUnlocked) return
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        if (BiometricManager.from(this).canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
            showLockSetupMessage()
            return
        }
        authPromptShowing = true
        val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    authPromptShowing = false
                    isUnlocked = true
                    buildShell()
                    render()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    authPromptShowing = false
                    if (!isUnlocked) showLockRetry(errString.toString())
                }
            })
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock Project 01 English")
            .setSubtitle("Fingerprint first; use your phone's screen-lock pattern as fallback.")
            .setAllowedAuthenticators(authenticators)
            .build()
        try { prompt.authenticate(info) }
        catch (_: Exception) {
            authPromptShowing = false
            showLockRetry("Authentication could not start. Check your phone's lock settings.")
        }
    }

    private fun showLockSetupMessage() {
        val screen = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(28), dp(28), dp(28), dp(28))
            setBackgroundColor(C_BG)
        }
        screen.addView(label("Set up your phone lock", 22, C_TEXT, true).apply { gravity = Gravity.CENTER })
        screen.addView(label("Enable a screen lock on your phone. Choose Pattern as the fallback; fingerprint will be requested first when enrolled.", 13, C_MUTED).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(18))
        })
        screen.addView(actionButton("Open phone security settings") {
            try { startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS)) }
            catch (_: Exception) { Toast.makeText(this@MainActivity, "Open Settings → Lock screen → Screen lock type.", Toast.LENGTH_LONG).show() }
        })
        screen.addView(actionButton("I set a lock — try again") { showAppLock() })
        setContentView(screen)
    }

    private fun showLockRetry(message: String) {
        val screen = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(28), dp(28), dp(28), dp(28))
            setBackgroundColor(C_BG)
        }
        screen.addView(label("Tracker locked", 22, C_TEXT, true).apply { gravity = Gravity.CENTER })
        screen.addView(label(message, 13, C_MUTED).apply { gravity = Gravity.CENTER; setPadding(0, dp(10), 0, dp(18)) })
        screen.addView(actionButton("Try again") { showAppLock() })
        setContentView(screen)
    }

    private fun buildShell() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(C_BG)
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(15), dp(18), dp(12))
        }
        val mark = TextView(this).apply {
            text = "1"
            textSize = 23f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFFF0A54B.toInt(), 0xFF42B9E8.toInt(), 0xFFAE91FF.toInt(), 0xFFF080A0.toInt())).apply {
                shape = GradientDrawable.OVAL
            }
        }
        header.addView(mark, LinearLayout.LayoutParams(dp(42), dp(42)))
        val titleBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(11), 0, 0, 0)
        }
        titleBox.addView(label("P1 SPEAKING TRACKER", 10, C_MUTED, true))
        titleBox.addView(label("Project 01 English", 18, C_TEXT, true))
        header.addView(titleBox, LinearLayout.LayoutParams(0, -2, 1f))
        headerSummary = label("365 days • Four pillars", 10, C_MUTED)
        header.addView(headerSummary)
        root.addView(header)

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
        }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(4), dp(16), dp(18))
        }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(6), dp(4), dp(7))
            background = rounded(C_NAV, 0)
        }
        navButtons = mutableMapOf()
        val navItems = listOf("Today" to "✓", "Calendar" to "▦", "Progress" to "▥", "Tests" to "◎", "More" to "•••")
        navItems.forEach { (name, glyph) ->
            val button = Button(this).apply {
                text = glyph + "\n" + name
                textSize = 10f
                isAllCaps = false
                setTextColor(if (page == name) C_ACCENT else C_MUTED)
                background = if (page == name) rounded(C_NAV_ACTIVE, 15) else rounded(C_NAV, 15)
                minHeight = dp(52)
                minimumHeight = dp(52)
                setPadding(dp(1), 0, dp(1), 0)
                setOnClickListener { page = name; render() }
            }
            navButtons[name] = button
            bottom.addView(button, LinearLayout.LayoutParams(0, dp(56), 1f).apply {
                marginStart = dp(2)
                marginEnd = dp(2)
            })
        }
        root.addView(bottom)
        setContentView(root)
    }

    private fun render() {
        content.removeAllViews()
        navButtons.forEach { (name, button) ->
            button.background = if (page == name) rounded(C_NAV_ACTIVE, 15) else rounded(C_NAV, 15)
            button.setTextColor(if (page == name) C_ACCENT else C_MUTED)
        }
        refreshHeader()
        if (challenges.isEmpty()) {
            renderImportRequired()
            return
        }
        when (page) {
            "Today" -> renderToday()
            "Calendar" -> renderDays()
            "Progress" -> renderProgress()
            "Tests" -> renderTests()
            "More" -> renderBackup()
        }
    }

    private fun refreshHeader() {
        if (challenges.isEmpty()) {
            headerSummary.text = "Import your 365-day plan to begin."
            return
        }
        val recorded = challenges.count { isChecked(videoKey(it, "recorded")) }
        val total = challenges.size
        val completeDays = (1..365).count { day ->
            val dayItems = challenges.filter { it.day == day }
            dayItems.size == 4 && dayItems.all { isChecked(videoKey(it, "published")) }
        }
        headerSummary.text = "Day $selectedDay of 365  •  $recorded/$total recorded  •  $completeDays days fully published"
    }

    private fun renderImportRequired() {
        addSpace(18)
        card {
            addView(label("Your 365-day challenge plan", 20, C_TEXT, true))
            addSpace(8)
            addView(label("Import the CSV file generated for Project 01 English. The app will load all four daily challenges and keep your checkmarks on this device.", 14, C_MUTED))
            addSpace(14)
            addView(actionButton("Import challenge CSV") { chooseCsv() })
            addSpace(8)
            addView(label("File: Project_01_English_365_Day_Video_Plan.csv", 12, C_MUTED))
        }
        addSpace(12)
        content.addView(label("No account or internet connection is needed. Your checklist progress stays on your phone.", 13, C_MUTED))
    }

    private fun renderToday() {
        val items = challenges.filter { it.day == selectedDay }.sortedBy { pillars.indexOf(it.pillar) }
        val first = items.firstOrNull()
        val recorded = items.count { isChecked(videoKey(it, "recorded")) }
        val published = items.count { isChecked(videoKey(it, "published")) }
        val date = Calendar.getInstance().apply {
            set(2027, Calendar.JANUARY, 1, 12, 0, 0)
            add(Calendar.DAY_OF_YEAR, selectedDay - 1)
        }
        val dateLabel = SimpleDateFormat("EEEE d MMMM", Locale.ENGLISH).format(date.time)
        addSectionTitle(dateLabel)
        card {
            val dayNav = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            dayNav.addView(actionButton("‹") { changeDay(-1) }, LinearLayout.LayoutParams(dp(48), dp(42)))
            dayNav.addView(label("DAY " + selectedDay.toString().padStart(3, '0') + " / 365", 12, C_MUTED, true).apply {
                gravity = Gravity.CENTER
            }, LinearLayout.LayoutParams(0, dp(42), 1f))
            dayNav.addView(actionButton("›") { changeDay(1) }, LinearLayout.LayoutParams(dp(48), dp(42)))
            addView(dayNav)
            addSpace(9)
            addView(label(published.toString() + " of 4 videos published", 21, C_TEXT, true))
            addView(label(recorded.toString() + " of 4 videos recorded", 12, C_MUTED))
            val progress = ProgressBar(this@MainActivity, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 4
                this.progress = published
                progressTintList = ColorStateList.valueOf(C_ACCENT)
                progressBackgroundTintList = ColorStateList.valueOf(C_LINE)
            }
            addView(progress, LinearLayout.LayoutParams(-1, dp(7)).apply { topMargin = dp(10) })
        }
        addSectionTitle("Today's four video challenges")
        if (items.size != 4) {
            card {
                addView(label("This day does not contain exactly four challenges. Re-import the original CSV.", 14, C_WARNING))
            }
        }
        items.forEach { challenge -> renderChallengeCard(challenge) }
    }

    private fun renderChallengeCard(challenge: Challenge) {
        card {
            addView(label(challenge.pillar.uppercase(), 11, C_ACCENT, true))
            addSpace(4)
            addView(label(challenge.title, 17, C_TEXT, true))
            addView(label("${challenge.type}  •  ${challenge.durationSeconds}s  •  ${challenge.difficulty}", 11, C_MUTED))
            addSpace(8)
            addView(label("CHALLENGE", 11, C_MUTED, true))
            addView(label(challenge.instructions, 13, C_TEXT))
            if (challenge.material.isNotBlank()) {
                addSpace(8)
                addView(label("SPEAKING MATERIAL", 11, C_MUTED, true))
                addView(label(challenge.material, 13, C_TEXT))
            }
            if (challenge.pillar == "Real-World Communication") {
                addSpace(10)
                if (challenge.aiScenario.isNotBlank()) {
                    addView(label("AI CONVERSATION", 11, C_ACCENT, true))
                    addView(label(challenge.aiScenario, 13, C_TEXT))
                }
                if (challenge.aiPersona.isNotBlank()) addView(label("AI persona: ${challenge.aiPersona}", 12, C_MUTED))
                if (challenge.myRole.isNotBlank()) addView(label("Your role: ${challenge.myRole}", 13, C_TEXT))
                if (challenge.objective.isNotBlank()) addView(label("Objective: ${challenge.objective}", 13, C_TEXT))
                if (challenge.opening.isNotBlank()) {
                    addSpace(6)
                    addView(label("SAY TO START", 11, C_MUTED, true))
                    addView(label(challenge.opening, 14, C_TEXT))
                    addView(actionButton("Copy opening statement") { copyText(challenge.opening) })
                }
                if (challenge.steering.isNotBlank()) {
                    addSpace(6)
                    addView(label("Conversation directions", 11, C_MUTED, true))
                    addView(label(challenge.steering, 13, C_TEXT))
                }
                if (challenge.privateMinutes.isNotBlank()) addView(label("Private conversation: ${challenge.privateMinutes} minutes", 12, C_MUTED))
                if (challenge.publishableSegment.isNotBlank()) addView(label("Video moment: ${challenge.publishableSegment}", 13, C_TEXT))
                addSpace(8)
                addView(actionButton("Open Nuance Labs") { openNuanceLabs() })
                addCheckbox("AI conversation completed", videoKey(challenge, "conversation"))
            }
            addSpace(8)
            addCheckbox("Challenge completed", videoKey(challenge, "completed"))
            addCheckbox("Video recorded", videoKey(challenge, "recorded"))
            addCheckbox("Video published", videoKey(challenge, "published"))
        }
    }

    private fun renderDays() {
        if (challenges.isEmpty()) { renderImportRequired(); return }
        val monthNames = listOf("January", "February", "March", "April", "May", "June",
            "July", "August", "September", "October", "November", "December")
        val monthIndex = selectedMonth.coerceIn(0, 11)
        val range = monthRanges[monthIndex]
        val firstWeekday = Calendar.getInstance().apply {
            set(2027, monthIndex, 1, 12, 0, 0)
        }.get(Calendar.DAY_OF_WEEK)
        val offset = (firstWeekday + 5) % 7
        addSectionTitle("Calendar")
        card {
            row {
                addView(actionButton("‹") { selectedMonth = (selectedMonth - 1).coerceAtLeast(0); render() },
                    LinearLayout.LayoutParams(dp(48), dp(42)))
                addView(label(monthNames[monthIndex] + " 2027", 18, C_TEXT, true).apply { gravity = Gravity.CENTER },
                    LinearLayout.LayoutParams(0, dp(42), 1f))
                addView(actionButton("›") { selectedMonth = (selectedMonth + 1).coerceAtMost(11); render() },
                    LinearLayout.LayoutParams(dp(48), dp(42)))
            }
            addSpace(9)
            val grid = GridLayout(this@MainActivity).apply { columnCount = 7; useDefaultMargins = false }
            listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach { name ->
                grid.addView(label(name, 10, C_MUTED, true).apply { gravity = Gravity.CENTER },
                    GridLayout.LayoutParams().apply { width = 0; height = dp(30); columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f) })
            }
            repeat(offset) {
                grid.addView(View(this@MainActivity), GridLayout.LayoutParams().apply {
                    width = 0; height = dp(54); columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                })
            }
            range.forEachIndexed { index, dayNumber ->
                val dateNumber = index + 1
                val status = dayProgress(dayNumber)
                val dayDate = Calendar.getInstance().apply {
                    set(2027, Calendar.JANUARY, 1, 12, 0, 0)
                    add(Calendar.DAY_OF_YEAR, dayNumber - 1)
                }
                val markers = buildList {
                    if (dayDate.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY) add("W")
                    if (dayNumber == range.last) add("M")
                }
                val statusMark = if (status == 2) "✓" else if (status == 1) "•" else ""
                val markerText = (listOf(statusMark).filter { it.isNotBlank() } + markers).joinToString(" ")
                val cell = TextView(this@MainActivity).apply {
                    text = if (markerText.isNotBlank()) dateNumber.toString() + "\n" + markerText else dateNumber.toString()
                    gravity = Gravity.CENTER
                    textSize = 13f
                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                    setTextColor(if (dayNumber == selectedDay) Color.WHITE else C_TEXT)
                    background = rounded(if (dayNumber == selectedDay) C_ACCENT_DARK else when (status) {
                        2 -> C_DONE
                        1 -> C_PARTIAL
                        else -> C_CARD_ALT
                    }, 11)
                    setOnClickListener {
                        selectedDay = dayNumber
                        page = "Today"
                        prefs.edit().putInt("selected_day", selectedDay).apply()
                        render()
                    }
                }
                grid.addView(cell, GridLayout.LayoutParams().apply {
                    width = 0; height = dp(54); columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(dp(2), dp(2), dp(2), dp(2))
                })
            }
            addView(grid, LinearLayout.LayoutParams(-1, -2))
            addSpace(8)
            addView(label("Complete    •    Partially checked    •    Not started", 11, C_MUTED))
        }
        val months = GridLayout(this).apply { columnCount = 3; useDefaultMargins = false }
        monthNames.forEachIndexed { index, monthName ->
            val button = actionButton(monthName.take(3), index == monthIndex) { selectedMonth = index; render() }
            months.addView(button, GridLayout.LayoutParams().apply {
                width = 0; height = dp(43); columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(3), dp(3), dp(3), dp(3))
            })
        }
        content.addView(months, LinearLayout.LayoutParams(-1, -2))
    }


    private fun dayProgress(day: Int): Int {
        val items = challenges.filter { it.day == day }
        if (items.isEmpty()) return 0
        val published = items.count { isChecked(videoKey(it, "published")) }
        val recorded = items.count { isChecked(videoKey(it, "recorded")) }
        return when {
            items.size == 4 && published == 4 -> 2
            recorded > 0 || published > 0 -> 1
            else -> 0
        }
    }

    private fun renderProgress() {
        val recorded = challenges.count { isChecked(videoKey(it, "recorded")) }
        val published = challenges.count { isChecked(videoKey(it, "published")) }
        val aiConversations = challenges.filter { it.pillar == "Real-World Communication" }
            .count { isChecked(videoKey(it, "conversation")) }
        val completeDays = (1..365).count { day ->
            val dayItems = challenges.filter { it.day == day }
            dayItems.size == 4 && dayItems.all { isChecked(videoKey(it, "published")) }
        }

        addSectionTitle("Your progress")
        card {
            val grid = GridLayout(this@MainActivity).apply {
                columnCount = 2
                useDefaultMargins = false
            }
            val stats = listOf(
                Triple(recorded.toString(), "videos recorded", C_TEXT),
                Triple(published.toString(), "videos published", C_ACCENT),
                Triple(aiConversations.toString(), "AI conversations", C_GREEN),
                Triple(completeDays.toString(), "fully published days", 0xFFFFC56A.toInt())
            )
            stats.forEachIndexed { index, stat ->
                val tile = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(13), dp(12), dp(10), dp(12))
                    background = rounded(C_CARD_ALT, 15)
                    addView(label(stat.first, 24, stat.third, true))
                    addView(label(stat.second, 11, C_MUTED))
                }
                grid.addView(tile, GridLayout.LayoutParams().apply {
                    width = 0
                    height = dp(82)
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(dp(3), dp(3), dp(3), dp(3))
                })
            }
            addView(grid, LinearLayout.LayoutParams(-1, -2))
        }

        addSectionTitle("The four pillars")
        pillars.forEach { pillar ->
            val items = challenges.filter { it.pillar == pillar }
            val done = items.count { isChecked(videoKey(it, "recorded")) }
            val posted = items.count { isChecked(videoKey(it, "published")) }
            card {
                addView(label(pillar, 15, C_TEXT, true))
                addView(label("$posted / 365 published  •  $done recorded", 12, C_MUTED))
                addProgressBar(posted, 365)
            }
        }
    }

    private fun weeklyReviewDay(week: Int): Int = (3 + (week - 1) * 7).coerceAtMost(365)

    private fun renderTests() {
        addSectionTitle("Private speaking tests")
        card {
            addView(label("Weekly and monthly assessments stay private. They are not extra public videos.", 12, C_MUTED))
            row {
                addView(actionButton("Weekly", testsMode == "Weekly") { testsMode = "Weekly"; render() },
                    LinearLayout.LayoutParams(0, dp(42), 1f))
                addView(actionButton("Monthly", testsMode == "Monthly") { testsMode = "Monthly"; render() },
                    LinearLayout.LayoutParams(0, dp(42), 1f))
            }
        }
        if (testsMode == "Weekly") {
            card {
                row {
                    addView(actionButton("‹") { selectedWeek = (selectedWeek - 1).coerceAtLeast(1); render() },
                        LinearLayout.LayoutParams(dp(48), dp(42)))
                    addView(label("Week " + selectedWeek + " of 52", 16, C_TEXT, true).apply { gravity = Gravity.CENTER },
                        LinearLayout.LayoutParams(0, dp(42), 1f))
                    addView(actionButton("›") { selectedWeek = (selectedWeek + 1).coerceAtMost(52); render() },
                        LinearLayout.LayoutParams(dp(48), dp(42)))
                }
                addSpace(8)
                val checkpointDay = weeklyReviewDay(selectedWeek)
                val checkpointDate = Calendar.getInstance().apply {
                    set(2027, Calendar.JANUARY, 1, 12, 0, 0)
                    add(Calendar.DAY_OF_YEAR, checkpointDay - 1)
                }
                val checkpointLabel = SimpleDateFormat("EEE d MMM", Locale.ENGLISH).format(checkpointDate.time)
                addView(label(checkpointLabel + "  •  Day " + checkpointDay, 12, C_MUTED))
                weeklyPrompts.forEachIndexed { index, prompt ->
                    addCheckbox(prompt, "weekly_" + checkpointDay + "_" + index)
                }
                addSpace(8)
                addCheckbox("Weekly assessment completed", "weekly_" + checkpointDay + "_complete")
            }
        } else {
            card {
                row {
                    addView(actionButton("‹") { selectedMonth = (selectedMonth - 1).coerceAtLeast(0); render() },
                        LinearLayout.LayoutParams(dp(48), dp(42)))
                    addView(label("Month " + (selectedMonth + 1) + " of 12", 16, C_TEXT, true).apply { gravity = Gravity.CENTER },
                        LinearLayout.LayoutParams(0, dp(42), 1f))
                    addView(actionButton("›") { selectedMonth = (selectedMonth + 1).coerceAtMost(11); render() },
                        LinearLayout.LayoutParams(dp(48), dp(42)))
                }
                addSpace(8)
                monthlyTests.forEachIndexed { index, test ->
                    addCheckbox(test, "monthly_" + (selectedMonth + 1) + "_" + index)
                }
                addSpace(8)
                addCheckbox("Monthly assessment completed", "monthly_" + (selectedMonth + 1) + "_complete")
            }
        }
    }

    private fun renderBackup() {
        card {
            addView(label("Challenge plan", 20, C_TEXT, true))
            addView(label(if (challenges.size == 1460) "365-day plan loaded • 1,460 video challenges" else "No challenge plan loaded", 13, C_MUTED))
            addSpace(10)
            addView(actionButton("Import or replace challenge CSV") { chooseCsv() })
        }
        card {
            addView(label("App lock", 18, C_TEXT, true))
            addView(label("Fingerprint is used first when enrolled. Android falls back to your phone's screen lock. Set the phone lock type to Pattern for pattern fallback.", 12, C_MUTED))
            addSpace(8)
            addView(actionButton("Open phone lock settings") {
                try { startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS)) }
                catch (_: Exception) { Toast.makeText(this@MainActivity, "Open Settings → Lock screen → Screen lock type.", Toast.LENGTH_LONG).show() }
            })
        }
        card {
            addView(label("Backup & restore", 20, C_TEXT, true))
            addView(label("Your daily checkmarks and selected day are saved on this device. Export a backup before changing phones or clearing app data.", 13, C_MUTED))
            addSpace(12)
            addView(actionButton("Export progress backup (JSON)") { exportBackup() })
            addSpace(8)
            addView(actionButton("Restore progress backup") { restoreBackup() })
        }
        card {
            addView(label("About this tracker", 17, C_TEXT, true))
            addView(label("Project 01 English • 365 days • Four daily video pillars • Local storage only", 13, C_MUTED))
            addView(label("The challenge plan is imported separately from the progress backup.", 12, C_MUTED))
        }
    }

    private fun addProgressBar(value: Int, maxValue: Int) {
        val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = maxValue.coerceAtLeast(1)
            progress = value.coerceIn(0, max)
            progressTintList = ColorStateList.valueOf(C_GREEN)
            progressBackgroundTintList = ColorStateList.valueOf(C_LINE)
        }
        (activeContainer ?: content).addView(bar, LinearLayout.LayoutParams(-1, dp(7)).apply { topMargin = dp(8) })
    }

    private fun changeDay(amount: Int) {
        selectedDay = (selectedDay + amount).coerceIn(1, 365)
        prefs.edit().putInt("selected_day", selectedDay).apply()
        render()
    }

    private fun chooseCsv() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_TITLE, "Project_01_English_365_Day_Video_Plan.csv")
        }
        startActivityForResult(intent, REQUEST_CSV)
    }

    private fun exportBackup() {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
            putExtra(Intent.EXTRA_TITLE, "Project01EnglishTrackerBackup.json")
        }
        startActivityForResult(intent, REQUEST_EXPORT)
    }

    private fun restoreBackup() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
        }
        startActivityForResult(intent, REQUEST_RESTORE)
    }

    @Deprecated("Uses the platform document picker for broad Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        try {
            when (requestCode) {
                REQUEST_CSV -> importCsv(uri)
                REQUEST_EXPORT -> writeBackup(uri)
                REQUEST_RESTORE -> readBackup(uri)
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Could not complete: ${e.message ?: "unknown error"}", Toast.LENGTH_LONG).show()
        }
    }

    private fun importCsv(uri: Uri) {
        val csv = contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            ?: throw IOException("Could not read the selected file")
        val parsed = parseChallenges(csv)
        validatePlan(parsed)
        File(filesDir, PLAN_FILE).writeText(csv, Charsets.UTF_8)
        challenges = parsed
        selectedDay = prefs.getInt("selected_day", 1).coerceIn(1, 365)
        page = "Today"
        render()
        Toast.makeText(this, "Loaded ${parsed.size} challenges for 365 days.", Toast.LENGTH_LONG).show()
    }

    private fun loadSavedPlan() {
        val file = File(filesDir, PLAN_FILE)
        if (!file.exists()) return
        try {
            val parsed = parseChallenges(file.readText(Charsets.UTF_8))
            validatePlan(parsed)
            challenges = parsed
        } catch (_: Exception) {
            challenges = emptyList()
        }
    }

    private fun parseChallenges(csv: String): List<Challenge> {
        val rows = parseCsvRows(csv)
        if (rows.size < 2) throw IOException("The CSV is empty")
        val headers = rows.first().mapIndexed { index, value ->
            (if (index == 0) value.removePrefix("\uFEFF") else value).trim() to index
        }.toMap()
        fun value(row: List<String>, name: String): String = headers[name]?.let { row.getOrNull(it).orEmpty() }.orEmpty()
        return rows.drop(1).filter { row -> row.any { it.isNotBlank() } }.map { row ->
            Challenge(
                day = value(row, "day_number").toIntOrNull() ?: 0,
                pillar = value(row, "pillar"),
                title = value(row, "video_title"),
                type = value(row, "challenge_type"),
                instructions = value(row, "challenge_instructions"),
                material = value(row, "speaking_material"),
                durationSeconds = value(row, "recording_duration_seconds"),
                difficulty = value(row, "difficulty_stage"),
                aiPersona = value(row, "ai_persona"),
                aiScenario = value(row, "ai_scenario"),
                myRole = value(row, "my_role"),
                objective = value(row, "conversation_objective"),
                opening = value(row, "spoken_opening_statement"),
                steering = value(row, "conversation_steering"),
                privateMinutes = value(row, "private_conversation_minutes"),
                publishableSegment = value(row, "publishable_segment"),
                weeklyDay = value(row, "weekly_cycle_day")
            )
        }
    }

    private fun parseCsvRows(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var quoted = false
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            when {
                ch == '"' && quoted && i + 1 < text.length && text[i + 1] == '"' -> {
                    field.append('"')
                    i++
                }
                ch == '"' -> quoted = !quoted
                ch == ',' && !quoted -> {
                    row.add(field.toString())
                    field.setLength(0)
                }
                (ch == '\n' || ch == '\r') && !quoted -> {
                    if (ch == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                    row.add(field.toString())
                    field.setLength(0)
                    if (row.any { it.isNotBlank() }) rows.add(row)
                    row = mutableListOf()
                }
                else -> field.append(ch)
            }
            i++
        }
        if (field.isNotEmpty() || row.isNotEmpty()) {
            row.add(field.toString())
            if (row.any { it.isNotBlank() }) rows.add(row)
        }
        return rows
    }

    private fun validatePlan(items: List<Challenge>) {
        if (items.size != 1460) throw IOException("Expected 1,460 rows; found ${items.size}")
        if (items.any { it.day !in 1..365 || it.pillar !in pillars }) throw IOException("The CSV contains an invalid day or pillar")
        for (day in 1..365) {
            val dayItems = items.filter { it.day == day }
            if (dayItems.size != 4 || dayItems.map { it.pillar }.toSet() != pillars.toSet()) {
                throw IOException("Day $day must contain exactly one challenge for each pillar")
            }
        }
        val aiItems = items.filter { it.pillar == "Real-World Communication" }
        if (aiItems.size != 365 || aiItems.any { it.aiScenario.isBlank() || it.opening.isBlank() }) {
            throw IOException("The CSV must contain 365 complete AI conversation challenges")
        }
    }

    private fun writeBackup(uri: Uri) {
        val state = JSONObject()
        prefs.all.forEach { (key, value) ->
            when (value) {
                is Boolean, is String, is Int, is Long, is Float -> state.put(key, value)
            }
        }
        val savedPlan = File(filesDir, PLAN_FILE)
        val backup = JSONObject()
            .put("app", "Project01EnglishTracker")
            .put("version", 2)
            .put("state", state)
            .put("planCsv", if (savedPlan.exists()) savedPlan.readText(Charsets.UTF_8) else "")
        contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(backup.toString(2)) }
            ?: throw IOException("Could not write backup")
        Toast.makeText(this, "Progress backup exported.", Toast.LENGTH_LONG).show()
    }

    private fun readBackup(uri: Uri) {
        val text = contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            ?: throw IOException("Could not read backup")
        val backup = JSONObject(text)
        if (backup.optString("app") != "Project01EnglishTracker") throw IOException("This is not a Project 01 Tracker backup")
        val restoredPlan = backup.optString("planCsv", "")
        if (restoredPlan.isNotBlank()) {
            val parsedPlan = parseChallenges(restoredPlan)
            validatePlan(parsedPlan)
            File(filesDir, PLAN_FILE).writeText(restoredPlan, Charsets.UTF_8)
            challenges = parsedPlan
        }
        val state = backup.getJSONObject("state")
        val editor = prefs.edit().clear()
        val keys = state.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            when (val value = state.get(key)) {
                is Boolean -> editor.putBoolean(key, value)
                is String -> editor.putString(key, value)
                is Int -> editor.putInt(key, value)
                is Long -> editor.putLong(key, value)
                is Number -> editor.putFloat(key, value.toFloat())
            }
        }
        editor.apply()
        selectedDay = prefs.getInt("selected_day", 1).coerceIn(1, 365)
        render()
        Toast.makeText(this, "Progress restored. Re-import the CSV if needed.", Toast.LENGTH_LONG).show()
    }

    private fun addSectionTitle(text: String) {
        content.addView(label(text, 18, C_TEXT, true).apply {
            setPadding(dp(2), dp(16), dp(2), dp(8))
        })
    }

    private fun card(build: LinearLayout.() -> Unit) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = rounded(C_CARD, 16)
        }
        val previous = activeContainer
        activeContainer = box
        box.build()
        activeContainer = previous
        content.addView(box, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
    }

    private fun row(build: LinearLayout.() -> Unit) {
        val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        line.build()
        (activeContainer ?: content).addView(line, LinearLayout.LayoutParams(-1, -2))
    }

    private fun addCheckbox(text: String, key: String) {
        val box = CheckBox(this).apply {
            this.text = text
            textSize = 13f
            setTextColor(C_TEXT)
            buttonTintList = ColorStateList.valueOf(C_ACCENT)
            isChecked = isChecked(key)
            setPadding(0, dp(2), 0, dp(2))
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean(key, checked).apply()
                refreshHeader()
            }
        }
        (activeContainer ?: content).addView(box, LinearLayout.LayoutParams(-1, -2))
    }

    private fun label(text: String, size: Int, color: Int, bold: Boolean = false): TextView = TextView(this).apply {
        this.text = text
        textSize = size.toFloat()
        setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
        setLineSpacing(dp(2).toFloat(), 1f)
    }

    private fun smallButton(text: String): Button = Button(this).apply {
        this.text = text
        textSize = 11f
        isAllCaps = false
        setTextColor(C_TEXT)
        background = rounded(C_CARD, 12)
        minHeight = 0
        minimumHeight = 0
        setPadding(dp(4), 0, dp(4), 0)
    }

    private fun actionButton(text: String, selected: Boolean = false, action: () -> Unit): Button = Button(this).apply {
        this.text = text
        textSize = 13f
        isAllCaps = false
        setTextColor(Color.WHITE)
        background = rounded(if (selected) C_ACCENT_DARK else C_CARD, 12)
        minHeight = dp(44)
        minimumHeight = dp(44)
        setOnClickListener { action() }
    }

    private fun rounded(color: Int, radius: Int): GradientDrawable = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private fun addSpace(height: Int) {
        (activeContainer ?: content).addView(View(this), LinearLayout.LayoutParams(1, dp(height)))
    }

    private fun dayKey(suffix: String) = "d_${selectedDay}_$suffix"

    private fun videoKey(challenge: Challenge, suffix: String): String {
        val index = pillars.indexOf(challenge.pillar).coerceAtLeast(0)
        return "d_${challenge.day}_video_${index}_$suffix"
    }

    private fun isChecked(key: String) = prefs.getBoolean(key, false)

    private fun copyText(text: String) {
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Project 01 challenge", text))
        Toast.makeText(this, "Copied.", Toast.LENGTH_SHORT).show()
    }

    private fun openNuanceLabs() {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://app.nuancelabs.ai/try")))
        } catch (_: Exception) {
            Toast.makeText(this, "Could not open the browser.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val REQUEST_CSV = 1001
        private const val REQUEST_EXPORT = 1002
        private const val REQUEST_RESTORE = 1003
        private const val PLAN_FILE = "challenge-plan.csv"

        private const val C_BG = 0xFF10141B.toInt()
        private const val C_CARD = 0xFF1B2330.toInt()
        private const val C_LINE = 0xFF344154.toInt()
        private const val C_TEXT = 0xFFF0F3F8.toInt()
        private const val C_MUTED = 0xFFA4AFBF.toInt()
        private const val C_ACCENT = 0xFF83ADFF.toInt()
        private const val C_ACCENT_DARK = 0xFF31558C.toInt()
        private const val C_GREEN = 0xFF55C99A.toInt()
        private const val C_WARNING = 0xFFFFC56A.toInt()
        private const val C_NAV = 0xFF141D30.toInt()
        private const val C_NAV_ACTIVE = 0xFF26365D.toInt()
        private const val C_CARD_ALT = 0xFF202B40.toInt()
        private const val C_DONE = 0xFF183D38.toInt()
        private const val C_PARTIAL = 0xFF403A29.toInt()
    }
}
