package com.app_health.app.feature.integrated

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

fun macroFeature() = AppFeature("macros", "Dinh dưỡng") { vm, navigate -> MacroScreen(vm, navigate) }

private val nutrientColors = listOf(Color(0xFFF144A7), Color(0xFF2DC4F4), Color(0xFFFFB715))

@Composable
private fun MacroRing(parts: List<Double>, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val stroke = 11.dp.toPx()
        val edge = minOf(size.width, size.height) - stroke
        val origin = Offset((size.width - edge) / 2, (size.height - edge) / 2)
        drawArc(Color(0xFFE9EBF0), 0f, 360f, false, origin, Size(edge, edge), style = Stroke(stroke))
        var angle = -90f
        parts.forEachIndexed { index, part ->
            val sweep = (part * 3.6).toFloat()
            if (sweep > 0) drawArc(nutrientColors[index], angle, sweep, false, origin, Size(edge, edge), style = Stroke(stroke))
            angle += sweep
        }
    }
}

/** Saved nutrition settings only; the reference's illustrative numbers are never used. */
@Composable
fun NutritionGoalSummary(target: NutritionDto, enabled: Boolean, onEdit: (() -> Unit)? = null) {
    FigmaCard {
        target.goal?.let { Text("Mục tiêu: ${nutritionGoalLabel(it)}", color = FigmaInk, fontWeight = FontWeight.SemiBold) }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.size(94.dp), contentAlignment = Alignment.Center) {
                MacroRing(listOf(target.protein_pct.toDouble(), target.carb_pct.toDouble(), target.fat_pct.toDouble()), Modifier.fillMaxSize())
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(target.effective_calorie_target?.uiNumber(0) ?: "—", color = FigmaInk, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text("kcal", color = FigmaMuted, style = MaterialTheme.typography.labelSmall)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                listOf(Triple("Chất đạm", target.protein_pct, target.protein_g), Triple("Đường bột", target.carb_pct, target.carb_g),
                    Triple("Chất béo", target.fat_pct, target.fat_g)).forEachIndexed { index, (name, percent, grams) ->
                    Text("$name  $percent% (${grams.uiNumber()}g)", color = FigmaInk, style = MaterialTheme.typography.bodySmall)
                    LinearProgressIndicator(progress = { percent / 100f }, modifier = Modifier.fillMaxWidth().height(3.dp),
                        color = nutrientColors[index], trackColor = Color(0xFFE8EAF0))
                }
            }
        }
        if (onEdit != null) FilledTonalButton(onClick = onEdit, enabled = enabled, modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color(0xFFF0F1F5), contentColor = FigmaInk)) {
            Text("Tùy chỉnh mục tiêu", fontWeight = FontWeight.Bold)
        }
    }
}

/** Warn about today's actual intake, using gram targets returned by the backend. */
@Composable
fun MacroIntakeWarning(state: AppState) {
    val macros = state.dashboard?.macros ?: return
    val target = state.nutrition ?: return
    val warnings = buildList {
        listOf(
            Triple("chất đạm", macros.protein_g, target.protein_g),
            Triple("đường bột", macros.carb_g, target.carb_g),
            Triple("chất béo", macros.fat_g, target.fat_g),
        ).forEach { (name, eaten, goal) ->
            if (eaten.isFinite() && goal.isFinite() && eaten - goal >= 0.05) {
                add("Bạn đã dùng ${eaten.display()} g $name, vượt mục tiêu ${goal.display()} g " +
                    "thêm ${(eaten - goal).display()} g trong ngày đã chọn. Hãy xem lại khẩu phần các bữa tiếp theo.")
            }
        }
    }
    HealthWarningPanel(warnings)
}

@Composable
fun MacroOverview(state: AppState) {
    val macros = state.dashboard?.macros ?: return
    val target = state.nutrition ?: return
    FigmaCard(title = "Dinh dưỡng trong ngày") {
        listOf(Triple("Chất đạm", macros.protein_g, target.protein_g), Triple("Đường bột", macros.carb_g, target.carb_g),
            Triple("Chất béo", macros.fat_g, target.fat_g)).forEachIndexed { index, (name, amount, goal) ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(name, color = FigmaInk)
                Text("${amount.display()} / ${goal.display()} g", color = FigmaMuted, style = MaterialTheme.typography.bodySmall)
            }
            LinearProgressIndicator(progress = { if (goal > 0) (amount / goal).toFloat().coerceIn(0f, 1f) else 0f },
                modifier = Modifier.fillMaxWidth().height(5.dp), color = nutrientColors[index], trackColor = Color(0xFFE8EAF0))
        }
        MacroIntakeWarning(state)
        MacroRing(listOf(macros.protein_pct, macros.carb_pct, macros.fat_pct), Modifier.fillMaxWidth().height(140.dp))
        Text("Chất đạm ${macros.protein_pct.display()}% • Đường bột ${macros.carb_pct.display()}% • Chất béo ${macros.fat_pct.display()}%", color = FigmaInk,
            style = MaterialTheme.typography.bodySmall)
        Text("Tỷ lệ năng lượng tính theo 4/4/9 kcal trên mỗi gram.", color = FigmaMuted, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun MacroScreen(vm: AppViewModel, navigate: (String) -> Unit = {}) {
    val state by vm.state.collectAsState()
    val target = state.nutrition
    var calories by rememberSaveable(target?.calorie_target) { mutableStateOf(target?.calorie_target?.let(::uiEditNumber) ?: "") }
    var protein by rememberSaveable(target?.protein_pct) { mutableStateOf((target?.protein_pct ?:25).toString()) }
    var carbs by rememberSaveable(target?.carb_pct) { mutableStateOf((target?.carb_pct ?:50).toString()) }
    var fat by rememberSaveable(target?.fat_pct) { mutableStateOf((target?.fat_pct ?:25).toString()) }
    var weight by rememberSaveable(target?.target_weight_kg) { mutableStateOf(target?.target_weight_kg?.let(::uiEditNumber) ?: "") }
    var customizing by rememberSaveable { mutableStateOf(false) }
    val p = protein.toIntOrNull(); val c = carbs.toIntOrNull(); val f = fat.toIntOrNull()
    val cal = inputNumber(calories); val w = inputNumber(weight)
    val goal = state.profile?.let { nutritionGoal(it.weight_kg, w, it.goal) }
    val automaticCalories = automaticGoalCalories(state.profile, w)
    val effectiveCalories = cal ?: automaticCalories
    val valid = p != null && c != null && f != null && p in 0..100 && c in 0..100 && f in 0..100 && p+c+f ==100 &&
        (calories.isBlank() || cal != null && cal in 500.0..10000.0) && (weight.isBlank() || w != null && w>20 && w<=400)
    val enabled = !state.busy && !state.loading && !state.uncertain
    FigmaPage {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(enabled = !state.busy, onClick = { navigate("profile") }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Về hồ sơ", tint = FigmaInk) }
            Text("Thiết lập mục tiêu", fontSize = 20.sp, color = FigmaInk, fontWeight = FontWeight.Bold)
        }
        FigmaTitle("1. Thông tin của bạn")
        FigmaCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Cân nặng hiện tại", color = FigmaMuted)
                Text(state.profile?.weight_kg?.let { "${it.display()} kg" } ?: "Chưa cập nhật", color = FigmaInk, fontWeight = FontWeight.Bold)
            }
            HorizontalDivider(color = Border)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("BMI", color = FigmaMuted)
                Text(state.profile?.bmi?.display() ?: "Chưa đủ dữ liệu", color = FigmaInk, fontWeight = FontWeight.Bold)
            }
            TextButton(enabled = !state.busy, onClick = { navigate("profile") }) { Text("Chỉnh sửa hồ sơ thể chất") }
        }
        FigmaTitle("2. Cân nặng mong muốn")
        NumberInput("Cân nặng mục tiêu (kg, không bắt buộc)",weight,enabled){
            weight=it
            // A new weight goal starts with the requested automatic calorie adjustment.
            calories=""
        }
        HealthWarningPanel(weightGoalWarnings(w, state.profile))
        FigmaTitle("3. Calo mục tiêu hàng ngày")
        FigmaCard {
            Text("Mục tiêu: ${goal?.let(::nutritionGoalLabel) ?: "Chưa đủ hồ sơ"}", color = FigmaInk, fontWeight = FontWeight.Bold)
            Text(effectiveCalories?.let { "${it.uiNumber(0)} kcal/ngày" } ?: "Cập nhật hồ sơ để tự tính calo.", color = FigmaInk)
            Text(when {
                cal != null -> "Đang dùng mức calo tùy chỉnh."
                goal == "lose" -> "Tự động: TDEE − 500 kcal/ngày."
                goal == "gain" -> "Tự động: TDEE + 300 kcal/ngày."
                else -> "Tự động: giữ cân bằng TDEE."
            }, color = FigmaMuted, style = MaterialTheme.typography.bodySmall)
        }
        HealthWarningPanel(calorieGoalWarnings(effectiveCalories, state.profile))
        FigmaTitle("4. Mục tiêu dinh dưỡng & đa lượng")
        if (p != null && c != null && f != null && p in 0..100 && c in 0..100 && f in 0..100 && p+c+f==100 && effectiveCalories != null) NutritionGoalSummary(
            NutritionDto(cal, effectiveCalories, p, c, f, w, effectiveCalories*p/400,
                effectiveCalories*c/400, effectiveCalories*f/900, goal), enabled)
        OutlinedButton(onClick={customizing=!customizing}, enabled=enabled, modifier=Modifier.fillMaxWidth()) {
            Text(if(customizing) "Ẩn tùy chỉnh" else "Tùy chỉnh mục tiêu")
        }
        if (customizing) {
            NumberInput("Calo/ngày (để trống tính theo mục tiêu)",calories,enabled){calories=it}
            TextButton(enabled=enabled,onClick={calories=""}) { Text("Dùng calo tự động") }
            FigmaCard {
                NumberInput("Chất đạm (%)",protein,enabled){protein=it}
                NumberInput("Đường bột (%)",carbs,enabled){carbs=it}
                NumberInput("Chất béo (%)",fat,enabled){fat=it}
                Text(if (p != null && c != null && f != null) "Tổng hiện tại ${p+c+f}% (phải bằng 100%)." else "Nhập đủ ba tỷ lệ; tổng phải bằng 100%.",
                    color = if (p != null && c != null && f != null && p+c+f != 100) Color(0xFF9A6300) else FigmaMuted,
                    style = MaterialTheme.typography.bodySmall)
            }
        }
        HealthWarningPanel(macroGoalWarnings(p, c, f, state.profile?.age))
        if (state.profile == null) HealthWarningPanel(listOf("Hãy cập nhật hồ sơ thể chất để so sánh cân nặng và calo mục tiêu với chỉ số cá nhân của bạn."))
        Button(enabled=enabled && valid,onClick={
            val submittedCal=cal; val submittedWeight=w
            val submittedP=p!!; val submittedC=c!!; val submittedF=f!!
            val payload=mapOf("calorie_target" to submittedCal,"protein_pct" to submittedP,
                "carb_pct" to submittedC,"fat_pct" to submittedF,"target_weight_kg" to submittedWeight)
            vm.write(reconcile={ctx ->
                val saved=vm.api.nutrition(ctx.owner)
                val found=saved.matchesGoal(submittedCal,submittedP,submittedC,submittedF,submittedWeight)
                if(found)vm.publish(ctx){it.withNutrition(saved)}
                found
            }) {ctx ->
                val saved=vm.api.saveNutrition(ctx.owner,payload)
                vm.publish(ctx){it.withNutrition(saved)}
            }
        },modifier=Modifier.fillMaxWidth().heightIn(min=50.dp),shape=RoundedCornerShape(28.dp)) { Text("Lưu mục tiêu", fontWeight = FontWeight.Bold) }
        target?.let { FigmaTitle("Mục tiêu đã lưu"); NutritionGoalSummary(it, enabled) }
        DateStrip(vm)
        MacroOverview(state)
    }
}
