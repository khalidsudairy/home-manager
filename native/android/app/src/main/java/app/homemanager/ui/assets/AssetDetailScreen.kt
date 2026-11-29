package app.homemanager.ui.assets

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.homemanager.R
import app.homemanager.data.model.Asset
import app.homemanager.data.model.AssetStatus
import app.homemanager.data.model.AssetType
import app.homemanager.data.model.DocumentOwner
import app.homemanager.data.model.StoredFile
import app.homemanager.data.model.VehicleEventKind
import app.homemanager.logic.Amounts
import app.homemanager.logic.AssetDateKind
import app.homemanager.logic.AssetMath
import app.homemanager.logic.Dates
import app.homemanager.logic.Ids
import app.homemanager.logic.JobLevel
import app.homemanager.logic.QrCodes
import app.homemanager.ui.LocalAppEnv
import app.homemanager.ui.common.currentPersonName
import app.homemanager.ui.common.rememberIsAdmin
import app.homemanager.ui.components.AmountInput
import app.homemanager.ui.components.Choice
import app.homemanager.ui.components.ChoiceChips
import app.homemanager.ui.components.DateInput
import app.homemanager.ui.components.FormScreen
import app.homemanager.ui.components.RemovedScreen
import app.homemanager.ui.components.FormSheet
import app.homemanager.ui.components.GradientButton
import app.homemanager.ui.components.IconTile
import app.homemanager.ui.components.KeyValue
import app.homemanager.ui.components.ListRow
import app.homemanager.ui.components.MaxContentWidth
import app.homemanager.ui.components.Note
import app.homemanager.ui.components.PhotoTile
import app.homemanager.ui.components.SecondaryButton
import app.homemanager.ui.components.SectionHeader
import app.homemanager.ui.components.Stat
import app.homemanager.ui.components.StatStrip
import app.homemanager.ui.components.StatusBadge
import app.homemanager.ui.components.StoredImage
import app.homemanager.ui.components.TextInput
import app.homemanager.ui.components.Tone
import app.homemanager.ui.components.assetIcon
import app.homemanager.ui.components.documentIcon
import app.homemanager.ui.components.namedIcon
import app.homemanager.ui.components.rememberFileSaver
import app.homemanager.ui.format.LocalFmt
import app.homemanager.ui.format.assetDateLabel
import app.homemanager.ui.format.assetStatusLabel
import app.homemanager.ui.format.assetTypeLabel
import app.homemanager.ui.format.categoryName
import app.homemanager.ui.format.docLabel
import app.homemanager.ui.format.dueText
import app.homemanager.ui.format.expiryText
import app.homemanager.ui.format.jobStatusLabel
import app.homemanager.ui.format.propertyNameById
import app.homemanager.ui.format.toneForDays
import app.homemanager.ui.format.vehicleEventLabel
import app.homemanager.ui.navigation.AssetFormRoute
import app.homemanager.ui.navigation.DocumentNewRoute
import app.homemanager.ui.navigation.DocumentRoute
import app.homemanager.ui.navigation.ExpenseDetailRoute
import app.homemanager.ui.navigation.JobDetailRoute
import app.homemanager.ui.navigation.JobFormRoute
import app.homemanager.ui.navigation.LocalAppNav
import app.homemanager.ui.navigation.ReportRoute
import app.homemanager.ui.navigation.StickerRoute
import app.homemanager.ui.platform.PickedBytes
import app.homemanager.ui.rememberSettings
import app.homemanager.ui.rememberStoreState
import app.homemanager.ui.rememberToday
import app.homemanager.ui.theme.HomeTheme
import app.homemanager.ui.theme.Radius
import app.homemanager.ui.theme.Space
import app.homemanager.ui.theme.tabular
import kotlinx.coroutines.launch

/** A label and a value on one line (detail pages). */
@Composable
fun DetailLine(label: String, value: String, divider: Boolean) {
    Column {
        if (divider) HorizontalDivider(color = HomeTheme.colors.line)
        Row(Modifier.fillMaxWidth().padding(vertical = Space.md), horizontalArrangement = Arrangement.spacedBy(Space.md)) {
            Text(label, color = HomeTheme.colors.muted, modifier = Modifier.weight(0.4f))
            Text(value, modifier = Modifier.weight(0.6f), textAlign = TextAlign.End)
        }
    }
}

/** Round white button over a photo (DESIGN.md). */
@Composable
fun FloatButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    FilledIconButton(
        onClick = onClick,
        colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color.White, contentColor = Color(0xFF222222)),
    ) { Icon(icon, contentDescription = label) }
}

/** An asset photo as a stored file. */
fun app.homemanager.data.model.AssetPhoto.file() = StoredFile(path, dataUrl, mime, size)

/** Saves photos to `assets/<id>/<photoId>.jpg` and adds them to the asset (web addAssetPhotos). */
@Composable
private fun rememberAddPhotos(asset: Asset, onError: (String?) -> Unit, onBusy: (Boolean) -> Unit): (List<PickedBytes>) -> Unit {
    val env = LocalAppEnv.current
    val saver = rememberFileSaver()
    val scope = rememberCoroutineScope()
    return { picked ->
        onBusy(true)
        scope.launch {
            val added = ArrayList<app.homemanager.data.model.AssetPhoto>()
            var error: String? = null
            for (f in picked) {
                val id = Ids.newId("ph")
                val out = saver.save(f, "assets/${asset.id}", "$id.jpg")
                val file = out.file
                if (file == null) {
                    error = out.error
                    break
                }
                added.add(env.houseActions.newPhoto(file, id))
            }
            if (added.isNotEmpty()) env.houseActions.addPhotos(asset.id, added)
            onError(error)
            onBusy(false)
        }
    }
}

/** Asset page (web assets/[id]/index.tsx). */
@Composable
fun AssetDetailScreen(assetId: String) {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val lang = rememberSettings().lang
    val data = rememberStoreState().data
    val today = rememberToday()
    val isAdmin = rememberIsAdmin()
    val myName = currentPersonName()
    val asset = data.assets.firstOrNull { it.id == assetId }
    if (asset == null) {
        RemovedScreen(nav::back)
        return
    }
    var photoError by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val addPhotos = rememberAddPhotos(asset, { photoError = it }, { busy = it })
    val picker = env.platform.rememberMediaPicker(multiple = true, onPicked = addPhotos)
    var sheet by remember { mutableStateOf<String?>(null) }
    var partName by rememberSaveable { mutableStateOf("") }
    var partSpec by rememberSaveable { mutableStateOf("") }
    var added by rememberSaveable { mutableStateOf<String?>(null) }

    val cost = data.assetCosts.firstOrNull { it.assetId == asset.id }
    val value = AssetMath.estimatedValue(asset, cost, today)
    val tco = AssetMath.totalCostOfOwnership(asset, cost, data.expenses, data.jobs, data.jobLogs)
    val dates = AssetMath.assetDates(asset, today)
    val myJobs = data.jobs.filter { it.assetId == asset.id }
    val jobIds = myJobs.map { it.id }.toSet()
    val logs = data.jobLogs.filter { it.jobId in jobIds }.sortedByDescending { it.date }
    val linked = data.expenses.filter { it.links?.assetId == asset.id }.sortedByDescending { it.date }.take(10)
    val docs = data.documents.filter { it.ownerType == DocumentOwner.asset && it.ownerId == asset.id }
    val events = data.vehicleEvents.filter { it.assetId == asset.id }.sortedByDescending { it.date }
    val v = asset.vehicle
    val km = AssetMath.latestKm(asset)
    val oilDue = AssetMath.oilChangeDue(asset)
    val c = HomeTheme.colors

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.TopCenter) {
        LazyColumn(Modifier.widthIn(max = MaxContentWidth).fillMaxWidth()) {
            item {
                AssetHero(asset) {
                    Row(Modifier.statusBarsPadding().fillMaxWidth().padding(horizontal = Space.lg, vertical = Space.sm)) {
                        FloatButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), nav::back)
                        Spacer(Modifier.weight(1f))
                        if (isAdmin) {
                            FloatButton(Icons.Outlined.PhotoCamera, stringResource(R.string.addPhotos)) { picker.pickPhotos() }
                            Spacer(Modifier.width(10.dp))
                            FloatButton(Icons.Outlined.Edit, stringResource(R.string.editAsset)) { nav.go(AssetFormRoute(asset.id)) }
                        }
                    }
                }
            }
            item {
                Column(
                    Modifier
                        .offset(y = (-22).dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = Radius.sheet, topEnd = Radius.sheet))
                        .background(MaterialTheme.colorScheme.background)
                        .padding(top = 22.dp, start = Space.screen, end = Space.screen, bottom = Space.xxl),
                ) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(asset.name, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                        Text(listOfNotNull(asset.brand, asset.model, asset.specs).joinToString(" · ").ifBlank { stringResource(assetTypeLabel(asset.type)) }, color = c.muted, textAlign = TextAlign.Center)
                        Text(listOfNotNull(asset.location, propertyNameById(data.properties, asset.propertyId)).joinToString(" · "), color = c.muted, textAlign = TextAlign.Center)
                        StatusBadge(
                            stringResource(assetStatusLabel(asset.status)),
                            when (asset.status) {
                                AssetStatus.working -> Tone.success
                                AssetStatus.wishlist -> Tone.neutral
                                else -> Tone.danger
                            },
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    Column(Modifier.padding(top = 18.dp), verticalArrangement = Arrangement.spacedBy(Space.md)) {
                        if (isAdmin && asset.status != AssetStatus.wishlist) {
                            StatStrip(
                                listOf(
                                    Stat(stringResource(R.string.valueNow), value?.let { fmt.money(it) } ?: "—"),
                                    Stat(stringResource(R.string.costOfOwnership), if (tco != 0.0) fmt.money(tco) else "—"),
                                    Stat(
                                        stringResource(R.string.warranty),
                                        asset.warrantyEnd?.let { fmt.date(it) } ?: stringResource(R.string.noWarranty),
                                        if (asset.warrantyEnd != null && asset.warrantyEnd < today) Tone.danger else null,
                                    ),
                                ),
                            )
                        }
                        val wish = asset.wishlist
                        if (asset.status == AssetStatus.wishlist && wish != null) {
                            Column {
                                wish.expectedPrice?.let { KeyValue(stringResource(R.string.expectedPrice), fmt.money(it), strong = true) }
                                wish.link?.let { KeyValue(stringResource(R.string.productLink), it) }
                            }
                        }
                        GradientButton(stringResource(R.string.reportProblem), onClick = { nav.go(ReportRoute(asset.id)) }, icon = Icons.Outlined.Warning, modifier = Modifier.fillMaxWidth())
                    }

                    AssetPhotoManager(asset, canEdit = isAdmin, onAdd = { picker.pickPhotos() }, onTake = { picker.takePhoto() }, busy = busy, error = photoError)

                    if (dates.isNotEmpty()) {
                        SectionHeader(stringResource(R.string.keyDates))
                        dates.forEachIndexed { i, d ->
                            val tone = toneForDays(d.days)
                            ListRow(
                                title = stringResource(assetDateLabel(d.kind)),
                                subtitle = fmt.date(d.date),
                                leading = {
                                    IconTile(
                                        when (d.kind) {
                                            AssetDateKind.oil -> Icons.Outlined.WaterDrop
                                            AssetDateKind.warranty -> Icons.Outlined.Shield
                                            else -> Icons.Outlined.DirectionsCar
                                        },
                                        if (tone == Tone.success) Tone.neutral else tone,
                                    )
                                },
                                trailing = { StatusBadge(assetDateText(d.kind, d.days, d.date), tone) },
                                divider = i > 0,
                            )
                        }
                    }

                    if (v != null) {
                        SectionHeader(stringResource(R.string.vehicleSection))
                        v.plate?.let { KeyValue(stringResource(R.string.plate), it) }
                        v.vin?.let { KeyValue(stringResource(R.string.vin), it) }
                        v.driverStaffId?.let { id -> KeyValue(stringResource(R.string.driver), data.staff.firstOrNull { it.id == id }?.name.orEmpty()) }
                        v.insuranceCompany?.let { KeyValue(stringResource(R.string.insuranceCompany), it) }
                        KeyValue(stringResource(R.string.mileage), km?.let { stringResource(R.string.kmValue, fmt.number(it)) } ?: "—", strong = true)
                        v.lastOil?.let { KeyValue(stringResource(R.string.lastOilChange), "${fmt.date(it.date)} · ${stringResource(R.string.kmValue, fmt.number(it.km))}") }
                        oilDue?.let { KeyValue(stringResource(R.string.date_oil), fmt.date(it), tone = if (Dates.daysBetween(today, it) < 0) Tone.danger else null) }
                        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SecondaryButton(stringResource(R.string.addReading), onClick = { sheet = "reading" }, icon = Icons.Outlined.Add, modifier = Modifier.weight(1f))
                            SecondaryButton(stringResource(R.string.oilDone), onClick = { env.houseActions.oilDone(asset.id) }, icon = Icons.Outlined.WaterDrop, modifier = Modifier.weight(1f))
                        }
                        SectionHeader(stringResource(R.string.finesAccidents), action = stringResource(R.string.add), onAction = { sheet = "event" })
                        if (events.isEmpty()) Text(stringResource(R.string.noHistory), color = c.muted)
                        events.forEachIndexed { i, e ->
                            ListRow(
                                title = stringResource(vehicleEventLabel(e.kind)),
                                subtitle = listOfNotNull(fmt.date(e.date), e.note).joinToString(" · "),
                                leading = { IconTile(if (e.kind == VehicleEventKind.fine) Icons.AutoMirrored.Outlined.ReceiptLong else Icons.Outlined.Warning) },
                                trailing = e.amount?.let { a -> { Text(fmt.money(a), style = MaterialTheme.typography.titleMedium.tabular()) } },
                                divider = i > 0,
                            )
                        }
                    }

                    asset.smart?.let { s ->
                        SectionHeader(stringResource(R.string.smartSection))
                        s.app?.let { KeyValue(stringResource(R.string.smartApp), it) }
                        s.hub?.let { KeyValue(stringResource(R.string.smartHub), it) }
                    }

                    if (asset.type != AssetType.vehicle && asset.status != AssetStatus.wishlist) {
                        SectionHeader(stringResource(R.string.spareParts))
                        asset.spareParts.orEmpty().forEachIndexed { i, p ->
                            ListRow(
                                title = p.name,
                                subtitle = p.spec,
                                leading = { IconTile(Icons.Outlined.Build) },
                                trailing = {
                                    SecondaryButton(stringResource(R.string.addToShopping), onClick = {
                                        val name = listOfNotNull(p.name, p.spec).joinToString(" ")
                                        env.houseActions.partToShopping(asset, name, myName)
                                        added = name
                                    }, icon = Icons.Outlined.ShoppingCart)
                                },
                                divider = i > 0,
                            )
                        }
                        added?.let { Text("${stringResource(R.string.addedToShopping)}: $it", color = c.success, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 6.dp)) }
                        if (isAdmin) {
                            Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Box(Modifier.weight(1f)) { TextInput(stringResource(R.string.partName), partName, { partName = it }) }
                                    Box(Modifier.weight(1f)) { TextInput(stringResource(R.string.partSpec), partSpec, { partSpec = it }) }
                                }
                                SecondaryButton(stringResource(R.string.addPart), onClick = {
                                    if (partName.isNotBlank()) {
                                        env.houseActions.addPart(asset.id, partName, partSpec)
                                        partName = ""
                                        partSpec = ""
                                    }
                                }, icon = Icons.Outlined.Add, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }

                    if (isAdmin && asset.status != AssetStatus.wishlist) {
                        SectionHeader(stringResource(R.string.maintenance), action = stringResource(R.string.add), onAction = { nav.go(JobFormRoute(assetId = asset.id)) })
                        if (myJobs.isEmpty() && logs.isEmpty()) Text(stringResource(R.string.noHistory), color = c.muted)
                        myJobs.forEachIndexed { i, j ->
                            val level = AssetMath.jobLevel(j, today)
                            val tone = when (level) {
                                JobLevel.overdue -> Tone.danger
                                JobLevel.soon -> Tone.warning
                                else -> Tone.neutral
                            }
                            val due = j.nextDue
                            ListRow(
                                title = j.title,
                                subtitle = due?.let { fmt.date(it) } ?: stringResource(jobStatusLabel(j.status)),
                                leading = { IconTile(Icons.Outlined.Build, tone) },
                                trailing = due?.let { d -> { StatusBadge(dueText(Dates.daysBetween(today, d)), tone) } },
                                divider = i > 0,
                                chevron = true,
                                onClick = { nav.go(JobDetailRoute(j.id)) },
                            )
                        }
                        for (l in logs.take(5)) {
                            ListRow(
                                title = myJobs.firstOrNull { it.id == l.jobId }?.title.orEmpty(),
                                subtitle = listOfNotNull(fmt.date(l.date), l.providerId?.let { id -> data.providers.firstOrNull { it.id == id }?.name }, l.note).joinToString(" · "),
                                leading = { IconTile(Icons.Outlined.History) },
                                trailing = l.cost?.let { cst -> { Text(fmt.money(cst), style = MaterialTheme.typography.titleMedium.tabular()) } },
                                divider = true,
                            )
                        }

                        if (linked.isNotEmpty()) {
                            SectionHeader(stringResource(R.string.linkedExpenses))
                            linked.forEachIndexed { i, e ->
                                val category = data.categories.firstOrNull { it.id == e.categoryId }
                                ListRow(
                                    title = data.stores.firstOrNull { it.id == e.storeId }?.name ?: e.note ?: categoryName(category, lang),
                                    subtitle = fmt.date(e.date),
                                    leading = { IconTile(namedIcon(category?.icon)) },
                                    trailing = { Text(fmt.money(e.amount), style = MaterialTheme.typography.titleMedium.tabular()) },
                                    divider = i > 0,
                                    onClick = { nav.go(ExpenseDetailRoute(e.id)) },
                                )
                            }
                        }

                        SectionHeader(stringResource(R.string.documents), action = stringResource(R.string.add), onAction = { nav.go(DocumentNewRoute(DocumentOwner.asset.name, asset.id)) })
                        if (docs.isEmpty()) Text(stringResource(R.string.noDocuments), color = c.muted)
                        docs.forEachIndexed { i, d ->
                            ListRow(
                                title = d.name,
                                subtitle = listOfNotNull(stringResource(docLabel(d.type)), d.pages?.let { stringResource(R.string.pagesCount, fmt.number(it)) } ?: d.fileName, fmt.date(d.addedOn)).joinToString(" · "),
                                leading = { IconTile(documentIcon(d.type)) },
                                trailing = d.expiry?.let { ex -> { Dates.daysBetween(today, ex).let { days -> StatusBadge(expiryText(days, ex), toneForDays(days)) } } },
                                divider = i > 0,
                                onClick = { nav.go(DocumentRoute(d.id)) },
                            )
                        }
                        HorizontalDivider(color = c.line, modifier = Modifier.padding(top = Space.xl))
                        ListRow(
                            title = stringResource(R.string.qrSticker),
                            subtitle = stringResource(R.string.qrStickerBody),
                            leading = { IconTile(Icons.Outlined.QrCode2) },
                            chevron = true,
                            onClick = { nav.go(StickerRoute(asset.id)) },
                        )
                    }
                }
            }
        }
    }

    when (sheet) {
        "reading" -> ReadingSheet(asset) { sheet = null }
        "event" -> EventSheet(asset) { sheet = null }
    }
}

/** Full-width hero: swipe through photos with a "1 / N" counter, or the gradient tile (web AssetHero). */
@Composable
private fun AssetHero(asset: Asset, overlay: @Composable () -> Unit) {
    val photos = asset.photos.orEmpty()
    Box(Modifier.fillMaxWidth().height(250.dp)) {
        if (photos.isEmpty()) {
            PhotoTile(assetIcon(asset.type), asset.hue, Modifier.fillMaxSize(), RoundedCornerShape(0.dp))
        } else {
            val pager = rememberPagerState { photos.size }
            HorizontalPager(pager, Modifier.fillMaxSize(), key = { photos[it].id }) { page ->
                StoredImage(photos[page].file(), Modifier.fillMaxSize())
            }
            if (photos.size > 1) {
                Text(
                    "${minOf(pager.currentPage + 1, photos.size)} / ${photos.size}",
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = Space.lg, bottom = 34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xB3222222))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
        overlay()
    }
}

/** Photos section: thumbnails, make cover, remove, add or take (web AssetPhotoManager). */
@Composable
private fun AssetPhotoManager(asset: Asset, canEdit: Boolean, onAdd: () -> Unit, onTake: () -> Unit, busy: Boolean, error: String?) {
    val env = LocalAppEnv.current
    val scope = rememberCoroutineScope()
    val photos = asset.photos.orEmpty()
    val c = HomeTheme.colors
    Column {
        SectionHeader(stringResource(R.string.photos))
        if (photos.isEmpty()) Text(stringResource(R.string.noPhotos), color = c.muted)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            photos.forEachIndexed { i, p ->
                Column(Modifier.width(96.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        Modifier
                            .size(96.dp)
                            .clip(RoundedCornerShape(Radius.tile))
                            .then(if (i == 0) Modifier.border(2.dp, c.ink, RoundedCornerShape(Radius.tile)) else Modifier),
                    ) {
                        StoredImage(p.file(), Modifier.fillMaxSize())
                        if (canEdit) {
                            Box(
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x8C000000))
                                    .clickable {
                                        scope.launch {
                                            env.files.delete(p.file())
                                            env.houseActions.removePhoto(asset.id, p.id)
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) { Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.removePhoto), tint = Color.White, modifier = Modifier.size(14.dp)) }
                        }
                    }
                    if (i == 0) {
                        Text(stringResource(R.string.cover), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    } else if (canEdit) {
                        Text(
                            stringResource(R.string.setCover),
                            style = MaterialTheme.typography.labelSmall.copy(textDecoration = TextDecoration.Underline),
                            color = c.muted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().clickable { env.houseActions.makeCover(asset.id, p.id) },
                        )
                    }
                }
            }
        }
        if (canEdit) {
            Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton(stringResource(R.string.addPhotos), onClick = onAdd, icon = Icons.Outlined.Upload, modifier = Modifier.weight(1f))
                SecondaryButton(stringResource(R.string.takePhoto), onClick = onTake, icon = Icons.Outlined.PhotoCamera, modifier = Modifier.weight(1f))
            }
        }
        if (busy) Text(stringResource(R.string.syncing), style = MaterialTheme.typography.labelMedium, color = c.muted, modifier = Modifier.padding(top = 6.dp))
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp)) }
    }
}

/** Odometer reading (web assets/[id]/reading.tsx). */
@Composable
private fun ReadingSheet(asset: Asset, onDismiss: () -> Unit) {
    val env = LocalAppEnv.current
    val fmt = LocalFmt.current
    val today = rememberToday()
    var km by rememberSaveable { mutableStateOf("") }
    var day by rememberSaveable { mutableStateOf<String?>(today) }
    var error by remember { mutableStateOf<String?>(null) }
    val invalid = stringResource(R.string.invalidAmount)
    val last = AssetMath.latestKm(asset)
    FormSheet(
        title = stringResource(R.string.addReading),
        onDismiss = onDismiss,
        footer = {
            GradientButton(stringResource(R.string.save), onClick = {
                val value = Amounts.parse(km) ?: 0.0
                val d = day
                if (value <= 0 || d == null || !Dates.isValidIsoDate(d)) {
                    error = invalid
                } else {
                    env.houseActions.addReading(asset.id, d, value)
                    close()
                }
            }, modifier = Modifier.fillMaxWidth())
        },
    ) {
        last?.let { Note("${stringResource(R.string.mileage)}: ${stringResource(R.string.kmValue, fmt.number(it))}") }
        TextInput(stringResource(R.string.kmLabel), km, { km = it }, keyboardType = androidx.compose.ui.text.input.KeyboardType.Number, error = error)
        DateInput(stringResource(R.string.date), day, { day = it })
    }
}

/** A traffic fine or an accident (web assets/[id]/event.tsx). */
@Composable
private fun EventSheet(asset: Asset, onDismiss: () -> Unit) {
    val env = LocalAppEnv.current
    val today = rememberToday()
    var kind by rememberSaveable { mutableStateOf(VehicleEventKind.fine) }
    var day by rememberSaveable { mutableStateOf<String?>(today) }
    var amount by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val invalid = stringResource(R.string.invalidDate)
    FormSheet(
        title = stringResource(R.string.addFine),
        onDismiss = onDismiss,
        footer = {
            GradientButton(stringResource(R.string.save), onClick = {
                val d = day
                if (d == null || !Dates.isValidIsoDate(d)) {
                    error = invalid
                } else {
                    env.houseActions.addVehicleEvent(asset.id, kind, d, Amounts.parse(amount)?.takeIf { it > 0 }, note)
                    close()
                }
            }, modifier = Modifier.fillMaxWidth())
        },
    ) {
        ChoiceChips(stringResource(R.string.assetType), listOf(Choice(VehicleEventKind.fine, stringResource(R.string.ve_fine)), Choice(VehicleEventKind.accident, stringResource(R.string.ve_accident))), kind) { kind = it }
        DateInput(stringResource(R.string.date), day, { day = it }, error = error)
        AmountInput(stringResource(R.string.amount), amount, { amount = it }, hint = stringResource(R.string.optional))
        TextInput(stringResource(R.string.note), note, { note = it }, hint = stringResource(R.string.optional))
    }
}

private fun escHtml(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

/** QR sticker for an asset: opens the asset in the app (web assets/[id]/sticker.tsx). Prints four. */
@Composable
fun StickerScreen(assetId: String) {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val data = rememberStoreState().data
    val asset = data.assets.firstOrNull { it.id == assetId }
    if (asset == null) {
        RemovedScreen(nav::back)
        return
    }
    val link = "homemanager://assets/${asset.id}"
    val matrix = remember(link) { QrCodes.matrix(link) }
    val propertyName = propertyNameById(data.properties, asset.propertyId)
    val print = env.platform.rememberPrinter()
    FormScreen(
        title = stringResource(R.string.qrSticker),
        onBack = nav::back,
        footer = {
            GradientButton(stringResource(R.string.printLabel), onClick = {
                val one = "<div class=\"s\">${QrCodes.svg(link, 160)}<div class=\"n\">${escHtml(asset.name)}</div><div class=\"p\">${escHtml(propertyName)}</div></div>"
                print(
                    asset.name,
                    """<!doctype html><html><head><meta charset="utf-8"><title>${escHtml(asset.name)}</title>
<style>body{font-family:system-ui,sans-serif;margin:24px}.s{display:inline-flex;flex-direction:column;align-items:center;gap:6px;border:1px dashed #999;border-radius:12px;padding:14px;margin:6px;width:220px}
.n{font-weight:700;font-size:15px;text-align:center}.p{color:#555;font-size:12px}</style></head><body>
${one.repeat(4)}
</body></html>""",
                )
            }, icon = Icons.Outlined.Print, modifier = Modifier.fillMaxWidth())
        },
    ) {
        Text(stringResource(R.string.qrStickerBody), color = HomeTheme.colors.muted)
        Column(Modifier.fillMaxWidth().padding(vertical = Space.md), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.clip(RoundedCornerShape(16.dp)).background(Color.White).padding(12.dp)) {
                // Always black on white so any scanner reads it, with the 4-module quiet zone.
                Canvas(Modifier.size(200.dp)) {
                    val n = matrix.size
                    val quiet = 4
                    val cell = size.width / (n + quiet * 2)
                    drawRect(Color.White)
                    for (r in 0 until n) for (col in 0 until n) {
                        if (matrix[r][col]) drawRect(Color.Black, Offset((col + quiet) * cell, (r + quiet) * cell), Size(cell + 0.5f, cell + 0.5f))
                    }
                }
            }
            Text(asset.name, style = MaterialTheme.typography.titleMedium)
            Text(propertyName, color = HomeTheme.colors.muted)
        }
    }
}
