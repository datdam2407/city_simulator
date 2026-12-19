package com.skytower.tycoon.engine

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import com.skytower.tycoon.engine.resident.CharacterAppearance
import com.skytower.tycoon.engine.resident.CharacterSpriteBaker
import com.skytower.tycoon.engine.resident.CharacterSpriteConfig
import com.skytower.tycoon.engine.resident.ElevatorSystem
import com.skytower.tycoon.engine.resident.EmoteType
import com.skytower.tycoon.engine.resident.ResidentAiController
import com.skytower.tycoon.engine.resident.ResidentDestinationBuffer
import com.skytower.tycoon.engine.resident.ResidentDestinationPicker
import com.skytower.tycoon.engine.resident.ResidentEntity
import com.skytower.tycoon.engine.resident.ResidentRoomType
import com.skytower.tycoon.engine.resident.ResidentState
import com.skytower.tycoon.engine.resident.SpriteAnimationController
import com.skytower.tycoon.simulation.GameConfig
import com.skytower.tycoon.simulation.RoomCategory
import com.skytower.tycoon.simulation.TowerQueries
import com.skytower.tycoon.simulation.WorldState
import kotlin.math.abs
import kotlin.math.sign
import kotlin.math.sin
import kotlin.random.Random

/**
 * Integrates the decoupled, allocation-free [ResidentAiController], [ElevatorSystem],
 * [SpriteAnimationController], and [CharacterSpriteBaker] into Sky Tower Tycoon's 2D world.
 *
 * Also manages the interactive tuxedo-and-fedora VIP Guest with the bouncing orange '$' coin bubble.
 */
class CitizenAI(
    context: Context? = null,
    seed: Int = 42,
) {
    private class VipGuest(
        var floorIndex: Int,
        var x: Float,
        var y: Float,
        var targetX: Float,
        var facing: Float = 1f,
        var animTime: Float = 0f,
        var lifetimeSec: Float = 36f,
    )

    private val spriteConfig: CharacterSpriteConfig = loadSpriteConfig(context)
    private val spriteBaker = CharacterSpriteBaker(spriteConfig)
    private val animationController = SpriteAnimationController(spriteConfig)

    val elevator = ElevatorSystem(
        shaftX = TowerLayout.liftCenterX(),
        floorToY = { TowerLayout.floorWalkY(it) },
        initialFloor = 0,
        speedPxPerSec = 128f,
        doorDwellSec = 0.65f,
    )

    val aiController = ResidentAiController(
        elevator = elevator,
        floorToY = { TowerLayout.floorWalkY(it) },
        animationController = animationController,
        seed = seed,
    )

    private val rnd = Random(seed)
    private val residents = ArrayList<ResidentEntity>(64)

    // Pre-allocated flat buffers for zero-GC room snapshots inside update(dt).
    private val roomFloors = IntArray(MAX_CACHED_ROOMS)
    private val roomLeftX = FloatArray(MAX_CACHED_ROOMS)
    private val roomRightX = FloatArray(MAX_CACHED_ROOMS)
    private val roomTypes = Array(MAX_CACHED_ROOMS) { ResidentRoomType.GENERIC }
    private var cachedRoomCount = 0

    private val jobIds = LongArray(MAX_CACHED_JOBS)
    private val jobFloors = IntArray(MAX_CACHED_JOBS)
    private val jobCenterX = FloatArray(MAX_CACHED_JOBS)
    private var cachedJobCount = 0

    private var cachedSlotsPerFloor = 13
    private var activeWorldRef: WorldState? = null

    private val paint = pixelPaint()
    private val bitmapPaint = Paint().apply {
        isAntiAlias = false
        isFilterBitmap = false
    }
    private val srcRect = Rect()
    private val dstRect = RectF()

    private var nextResidentId = 1
    private var syncTimer = 0f
    private var visualClockSec = 0f

    @Volatile
    private var activeVip: VipGuest? = null
    private var vipCooldownSec: Float = 2.5f

    private val residentShirts = intArrayOf(
        0xFFE85D75.toInt(), 0xFF4CC9F0.toInt(), 0xFF52B788.toInt(),
        0xFFF4A261.toInt(), 0xFFA569BD.toInt(), 0xFFEC7063.toInt(),
    )
    private val workerShirts = intArrayOf(
        0xFF3A86FF.toInt(), 0xFF2B59C3.toInt(), 0xFF3D5A80.toInt(), 0xFF5E60CE.toInt(),
    )
    private val skinTones = intArrayOf(
        0xFFFFD6A5.toInt(), 0xFFF1C27D.toInt(), 0xFFE0AC69.toInt(), 0xFFC68642.toInt(),
    )
    private val hairColors = intArrayOf(
        0xFF2B1B17.toInt(), 0xFF5C3A21.toInt(), 0xFFD99B26.toInt(), 0xFF7B2D26.toInt(), 0xFF475569.toInt(),
    )

    private val destinationPicker = ResidentDestinationPicker { resident, out ->
        val world = activeWorldRef ?: return@ResidentDestinationPicker false
        if (resident.roleTag == ROLE_BUILDER) {
            val fl = if (rnd.nextFloat() < 0.35f && world.floor(-1)?.isConstructing == false) -1 else 0
            val destX = TowerLayout.slotsLeft() + 18f + rnd.nextFloat() * (5.5f * TowerLayout.SLOT_W)
            out.floor = fl
            out.targetX = destX
            out.roomType = ResidentRoomType.GENERIC
            out.interactMinX = destX - 8f
            out.interactMaxX = destX + 8f
            out.canUseElevator = canUseCoreLift(world, resident.currentFloor, fl)
            out.fallbackStairX = TowerLayout.stairCenterX()
            return@ResidentDestinationPicker true
        }

        if (cachedRoomCount > 0 && rnd.nextFloat() < 0.88f) {
            val idx = rnd.nextInt(cachedRoomCount)
            val fl = roomFloors[idx]
            val minX = roomLeftX[idx]
            val maxX = roomRightX[idx]
            val span = (maxX - minX).coerceAtLeast(4f)
            val destX = minX + rnd.nextFloat() * span
            out.floor = fl
            out.targetX = destX
            out.roomType = roomTypes[idx]
            out.interactMinX = minX
            out.interactMaxX = maxX
            out.canUseElevator = canUseCoreLift(world, resident.currentFloor, fl)
            out.fallbackStairX = TowerLayout.stairCenterX()
            true
        } else {
            val destX = TowerLayout.slotsLeft() + 16f +
                rnd.nextFloat() * (cachedSlotsPerFloor * TowerLayout.SLOT_W - 32f)
            out.floor = resident.currentFloor
            out.targetX = destX
            out.roomType = ResidentRoomType.GENERIC
            out.interactMinX = destX - 8f
            out.interactMaxX = destX + 8f
            out.canUseElevator = true
            out.fallbackStairX = TowerLayout.stairCenterX()
            true
        }
    }

    /** Current world Y of the Lift Core cabin (feet baseline), used by [TowerStructureRenderer]. */
    fun elevatorCabinY(): Float = elevator.cabinY

    /** True when the Lift Core cabin is stopped at a floor with doors open. */
    fun elevatorDoorsOpen(): Boolean = elevator.doorsOpen

    fun update(dt: Float, world: WorldState, config: GameConfig) {
        visualClockSec += dt
        activeWorldRef = world

        syncTimer -= dt
        if (syncTimer <= 0f) {
            syncTimer = 0.4f
            syncPopulation(world, config)
        }

        snapshotRoomsAndJobs(world, config)
        assignBuilderJobs(world)

        aiController.update(
            dt = dt,
            residents = residents,
            count = residents.size,
            destinationPicker = destinationPicker,
        )

        updateVipGuest(dt, world)
    }

    private fun snapshotRoomsAndJobs(world: WorldState, config: GameConfig) {
        cachedRoomCount = 0
        cachedJobCount = 0
        synchronized(world.lock) {
            cachedSlotsPerFloor = world.slotsPerFloor
            val floors = world.floors
            for (fi in 0 until floors.size) {
                val floor = floors[fi]
                if (floor.isConstructing) continue
                val slots = floor.slots
                for (si in 0 until slots.size) {
                    val room = slots[si] ?: continue
                    if (room.isBusy) {
                        if (cachedJobCount < MAX_CACHED_JOBS) {
                            jobIds[cachedJobCount] = room.id
                            jobFloors[cachedJobCount] = room.floorIndex
                            jobCenterX[cachedJobCount] = TowerLayout.slotCenterX(room.slotIndex, room.widthSlots)
                            cachedJobCount++
                        }
                    } else if (room.isOperational && room.typeId != TowerQueries.ELEVATOR_ID) {
                        if (cachedRoomCount < MAX_CACHED_ROOMS) {
                            val left = TowerLayout.slotLeft(room.slotIndex) + 10f
                            val right = (TowerLayout.slotRight(room.slotIndex, room.widthSlots) - 10f).coerceAtLeast(left + 4f)
                            roomFloors[cachedRoomCount] = room.floorIndex
                            roomLeftX[cachedRoomCount] = left
                            roomRightX[cachedRoomCount] = right
                            roomTypes[cachedRoomCount] = mapRoomType(room.typeId, config)
                            cachedRoomCount++
                        }
                    }
                }
            }
        }
    }

    private fun assignBuilderJobs(world: WorldState) {
        val count = residents.size
        for (i in 0 until count) {
            val r = residents[i]
            if (r.roleTag != ROLE_BUILDER) continue

            // Clear completed construction jobs.
            if (r.assignedJobId >= 0L && !isJobActive(r.assignedJobId)) {
                r.assignedJobId = -1L
                r.activeRoomType = ResidentRoomType.GENERIC
                r.state = ResidentState.IDLE
                r.stateTimer = 0.35f
            }

            // Pick an unassigned active construction job if available.
            if (r.assignedJobId < 0L) {
                for (j in 0 until cachedJobCount) {
                    val jId = jobIds[j]
                    if (!isJobAssigned(jId)) {
                        r.assignedJobId = jId
                        val fl = jobFloors[j]
                        val destX = jobCenterX[j] + (rnd.nextFloat() - 0.5f) * 18f
                        aiController.assignDestination(
                            resident = r,
                            targetFloor = fl,
                            targetX = destX,
                            roomType = ResidentRoomType.CONSTRUCTION,
                            interactMinX = destX - 6f,
                            interactMaxX = destX + 6f,
                            canUseElevator = canUseCoreLift(world, r.currentFloor, fl),
                            fallbackStairX = TowerLayout.stairCenterX(),
                        )
                        break
                    }
                }
            }
        }
    }

    private fun isJobActive(jobId: Long): Boolean {
        for (j in 0 until cachedJobCount) {
            if (jobIds[j] == jobId) return true
        }
        return false
    }

    private fun isJobAssigned(jobId: Long): Boolean {
        for (i in 0 until residents.size) {
            if (residents[i].assignedJobId == jobId) return true
        }
        return false
    }

    private fun canUseCoreLift(world: WorldState, fromFloor: Int, toFloor: Int): Boolean =
        synchronized(world.lock) { TowerQueries.coreLiftConnects(world, fromFloor, toFloor) }

    private fun mapRoomType(typeId: String, config: GameConfig): ResidentRoomType = when (typeId) {
        "sky_pool", "pool" -> ResidentRoomType.SKY_POOL
        "spa", "sauna", "wellness" -> ResidentRoomType.SPA
        "cafe", "bistro", "restaurant", "bakery" -> ResidentRoomType.CAFE
        else -> {
            val type = config.roomTypeOrNull(typeId)
            when (type?.category) {
                RoomCategory.OFFICE -> ResidentRoomType.OFFICE
                RoomCategory.FOOD -> ResidentRoomType.CAFE
                RoomCategory.HOME -> ResidentRoomType.HOME
                else -> ResidentRoomType.GENERIC
            }
        }
    }

    private fun updateVipGuest(dt: Float, world: WorldState) {
        val vip = activeVip
        if (vip == null) {
            vipCooldownSec -= dt
            if (vipCooldownSec <= 0f) {
                val floorIdx = synchronized(world.lock) {
                    var picked = 0
                    var seen = 0
                    for (f in world.floors) {
                        if (!f.isConstructing) {
                            seen++
                            if (rnd.nextInt(seen) == 0) picked = f.index
                        }
                    }
                    picked
                }
                val minX = TowerLayout.slotsLeft() + 14f
                val maxX = TowerLayout.slotsLeft() + 4.2f * TowerLayout.SLOT_W
                val startX = minX + rnd.nextFloat() * 36f
                activeVip = VipGuest(
                    floorIndex = floorIdx,
                    x = startX,
                    y = TowerLayout.floorWalkY(floorIdx),
                    targetX = maxX - rnd.nextFloat() * 48f,
                )
            }
            return
        }

        vip.animTime += dt
        vip.lifetimeSec -= dt
        if (vip.lifetimeSec <= 0f) {
            activeVip = null
            vipCooldownSec = 18f
            return
        }

        val dx = vip.targetX - vip.x
        val step = 22f * dt
        if (abs(dx) <= step) {
            vip.x = vip.targetX
            val minX = TowerLayout.slotsLeft() + 14f
            val maxX = TowerLayout.slotsLeft() + 4.5f * TowerLayout.SLOT_W
            vip.targetX = minX + rnd.nextFloat() * (maxX - minX)
        } else {
            vip.facing = sign(dx)
            vip.x += vip.facing * step
        }
        vip.y = TowerLayout.floorWalkY(vip.floorIndex)
    }

    /** Returns (floorIndex, worldX) if the tap hit the VIP Guest or their bouncing orange coin bubble. */
    fun hitTestVip(wx: Float, wy: Float): Pair<Int, Float>? {
        val vip = activeVip ?: return null
        val inX = wx in (vip.x - 16f)..(vip.x + 16f)
        val inY = wy in (vip.y - 44f)..(vip.y + 4f)
        return if (inX && inY) vip.floorIndex to vip.x else null
    }

    /** Dismisses the currently active VIP Guest after the player collects their bonus coins. */
    fun collectVip(): Boolean {
        if (activeVip == null) return false
        activeVip = null
        vipCooldownSec = 20f
        return true
    }

    private fun syncPopulation(world: WorldState, config: GameConfig) {
        val desiredBuilders: Int
        val desiredResidents: Int
        val desiredWorkers: Int
        var homeFloorCount = 0
        var officeFloorCount = 0
        val homeFloors = IntArray(32)
        val officeFloors = IntArray(32)

        synchronized(world.lock) {
            desiredBuilders = world.maxBuilders.coerceIn(1, 8)
            var homes = 0
            var offices = 0
            for (floor in world.floors) {
                if (floor.isConstructing) continue
                for (r in floor.slots) {
                    if (r == null || !r.isOperational) continue
                    val cat = config.roomType(r.typeId).category
                    if (cat == RoomCategory.HOME || cat == RoomCategory.FOOD || cat == RoomCategory.DECOR) {
                        homes += 1
                        if (homeFloorCount < homeFloors.size) homeFloors[homeFloorCount++] = r.floorIndex
                    } else if (cat == RoomCategory.OFFICE) {
                        offices += 1
                        if (officeFloorCount < officeFloors.size) officeFloors[officeFloorCount++] = r.floorIndex
                    }
                }
            }
            desiredResidents = (homes * 2).coerceAtMost(40)
            desiredWorkers = (offices * 2).coerceAtMost(32)
        }

        reconcileRole(ROLE_BUILDER, desiredBuilders) { 0 }
        reconcileRole(ROLE_RESIDENT, desiredResidents) {
            if (homeFloorCount > 0) homeFloors[rnd.nextInt(homeFloorCount)] else 0
        }
        reconcileRole(ROLE_WORKER, desiredWorkers) {
            if (officeFloorCount > 0) officeFloors[rnd.nextInt(officeFloorCount)] else 0
        }
    }

    private fun reconcileRole(roleTag: Int, desired: Int, spawnFloor: () -> Int) {
        var current = 0
        for (i in 0 until residents.size) {
            if (residents[i].roleTag == roleTag) current++
        }

        if (current < desired) {
            val toAdd = desired - current
            for (k in 0 until toAdd) {
                val fl = spawnFloor()
                val x = TowerLayout.slotsLeft() + 20f + rnd.nextFloat() * 240f
                val appearance = buildAppearance(roleTag)
                val baked = spriteBaker.getOrBake(appearance)
                val entity = ResidentEntity(
                    id = nextResidentId++,
                    appearance = appearance,
                    currentFloor = fl,
                    x = x,
                    y = TowerLayout.floorWalkY(fl),
                    speed = if (roleTag == ROLE_BUILDER) 62f else 34f + rnd.nextFloat() * 14f,
                    spriteSheet = baked.bitmap,
                    composeSprite = baked.imageBitmap,
                ).apply {
                    this.roleTag = roleTag
                    this.stateTimer = 0.5f + rnd.nextFloat() * 2.0f
                }
                residents.add(entity)
            }
        } else if (current > desired) {
            var toRemove = current - desired
            for (i in residents.size - 1 downTo 0) {
                if (toRemove <= 0) break
                val r = residents[i]
                if (r.roleTag == roleTag && r.assignedJobId < 0L) {
                    residents.removeAt(i)
                    toRemove--
                }
            }
        }
    }

    private fun buildAppearance(roleTag: Int): CharacterAppearance {
        val skin = skinTones[rnd.nextInt(skinTones.size)]
        val hairColor = hairColors[rnd.nextInt(hairColors.size)]
        val hairStyles = CharacterAppearance.HairStyle.entries
        val hairStyle = hairStyles[rnd.nextInt(hairStyles.size)]
        return when (roleTag) {
            ROLE_BUILDER -> CharacterAppearance(
                skinColor = skin,
                hairColor = hairColor,
                hairStyle = CharacterAppearance.HairStyle.SHORT,
                shirtColor = 0xFF4ADE80.toInt(),
                pantsColor = 0xFF2B4C7E.toInt(),
                accessory = CharacterAppearance.Accessory.HARD_HAT,
            )
            ROLE_WORKER -> CharacterAppearance(
                skinColor = skin,
                hairColor = hairColor,
                hairStyle = hairStyle,
                shirtColor = workerShirts[rnd.nextInt(workerShirts.size)],
                pantsColor = 0xFF1F2937.toInt(),
                accessory = CharacterAppearance.Accessory.NECKTIE,
            )
            else -> CharacterAppearance(
                skinColor = skin,
                hairColor = hairColor,
                hairStyle = hairStyle,
                shirtColor = residentShirts[rnd.nextInt(residentShirts.size)],
                pantsColor = 0xFF2C3545.toInt(),
                accessory = if (rnd.nextFloat() < 0.2f) CharacterAppearance.Accessory.CAP
                else if (rnd.nextFloat() < 0.15f) CharacterAppearance.Accessory.SUNGLASSES
                else CharacterAppearance.Accessory.NONE,
            )
        }
    }

    fun draw(canvas: Canvas, nightFactor: Float = 0f) {
        val deepNight = nightFactor > 0.68f
        val count = residents.size
        for (i in 0 until count) {
            val r = residents[i]
            // Most residents tuck into bed at deep night; keep builders & night owls strolling.
            if (deepNight && r.roleTag == ROLE_RESIDENT && (r.id % 3 != 0)) continue
            drawResidentSprite(canvas, r)
        }
        activeVip?.let { drawVipGuest(canvas, it) }
    }

    private fun drawResidentSprite(canvas: Canvas, r: ResidentEntity) {
        val sheet = r.spriteSheet ?: return
        val fw = spriteConfig.frameWidth
        val fh = spriteConfig.frameHeight
        val clippedPx = r.bottomClipPx.coerceIn(0, fh - 1)
        val visibleH = fh - clippedPx

        val drawW = fw * SPRITE_WORLD_SCALE
        val drawH = visibleH * SPRITE_WORLD_SCALE
        val left = r.x - drawW * 0.5f
        val top = r.y - drawH - (if (clippedPx > 0) 1.5f else 0f)

        // Contact shadow on floor (hidden when submerged in pool).
        if (clippedPx == 0) {
            paint.color = 0x55000000
            canvas.drawRect(r.x - 4.5f, r.y - 1.5f, r.x + 4.5f, r.y + 0.5f, paint)
        }

        srcRect.set(
            r.animFrame * fw,
            r.animRow * fh,
            (r.animFrame + 1) * fw,
            r.animRow * fh + visibleH,
        )
        dstRect.set(left, top, left + drawW, top + drawH)

        if (r.facingLeft) {
            canvas.save()
            canvas.scale(-1f, 1f, r.x, top + drawH * 0.5f)
            canvas.drawBitmap(sheet, srcRect, dstRect, bitmapPaint)
            canvas.restore()
        } else {
            canvas.drawBitmap(sheet, srcRect, dstRect, bitmapPaint)
        }

        // Builder hammering overlay when actively constructing a room.
        if (r.roleTag == ROLE_BUILDER && r.state == ResidentState.INTERACTING && r.assignedJobId >= 0L) {
            val dir = if (r.facingLeft) -1f else 1f
            val swing = sin(visualClockSec * 14f)
            val hx = r.x + 5.5f * dir
            val hy = r.y - 12f + swing * 4f
            paint.color = 0xFF8B5A2B.toInt()
            canvas.drawRect(r.x + 2f * dir, r.y - 11f, hx, hy, paint)
            paint.color = 0xFFCFD8DC.toInt()
            canvas.drawRect(hx - 2.5f, hy - 2f, hx + 2.5f, hy + 1.5f, paint)
            if (swing > 0.7f) {
                paint.color = 0xFFFFF176.toInt()
                canvas.drawRect(hx - 1f, hy + 2f, hx + 1.5f, hy + 4.5f, paint)
            }
        }

        // Crisp pixel emote bubble above head when triggered.
        if (r.emote != EmoteType.NONE) {
            drawEmoteBubble(canvas, r.x, top - 2f, r.emote)
        }
    }

    private fun drawEmoteBubble(canvas: Canvas, cx: Float, headTopY: Float, emote: EmoteType) {
        val bob = sin(visualClockSec * 6f) * 1.4f
        val bubW = 10f
        val bubH = 9f
        val bx = cx - bubW * 0.5f
        val by = headTopY - bubH + bob

        paint.color = 0xFF1E293B.toInt()
        canvas.drawRect(bx - 1f, by - 1f, bx + bubW + 1f, by + bubH + 1f, paint)
        paint.color = 0xFFFDFBF7.toInt()
        canvas.drawRect(bx, by, bx + bubW, by + bubH, paint)
        canvas.drawRect(cx - 1f, by + bubH, cx + 1f, by + bubH + 1.5f, paint)

        when (emote) {
            EmoteType.HEART -> {
                paint.color = 0xFFEF4444.toInt()
                canvas.drawRect(bx + 2f, by + 2f, bx + 4.5f, by + 4.5f, paint)
                canvas.drawRect(bx + 5.5f, by + 2f, bx + 8f, by + 4.5f, paint)
                canvas.drawRect(bx + 2.5f, by + 4f, bx + 7.5f, by + 5.8f, paint)
                canvas.drawRect(bx + 4f, by + 5.5f, bx + 6f, by + 7.2f, paint)
            }
            EmoteType.MUSIC_NOTE -> {
                paint.color = 0xFF3B82F6.toInt()
                canvas.drawRect(bx + 3f, by + 1.5f, bx + 7.5f, by + 2.8f, paint)
                canvas.drawRect(bx + 3f, by + 2.5f, bx + 4.2f, by + 6.5f, paint)
                canvas.drawRect(bx + 6.3f, by + 2.5f, bx + 7.5f, by + 6f, paint)
                canvas.drawRect(bx + 2f, by + 5.8f, bx + 4.2f, by + 7.4f, paint)
                canvas.drawRect(bx + 5.3f, by + 5.2f, bx + 7.5f, by + 6.8f, paint)
            }
            EmoteType.EXCLAMATION -> {
                paint.color = 0xFFF59E0B.toInt()
                canvas.drawRect(bx + 4.2f, by + 1.5f, bx + 5.8f, by + 5.2f, paint)
                canvas.drawRect(bx + 4.2f, by + 6.2f, bx + 5.8f, by + 7.6f, paint)
            }
            EmoteType.NONE -> Unit
        }
    }

    /** Draws the tuxedo + fedora VIP Guest with a bouncing orange '$' coin bubble. */
    private fun drawVipGuest(canvas: Canvas, vip: VipGuest) {
        val bob = abs(sin(vip.animTime * 8f)) * 1.4f
        val leg = sin(vip.animTime * 8f) * 1.6f
        val cx = vip.x
        val footY = vip.y

        paint.color = 0x66000000
        canvas.drawRect(cx - 5f, footY - 1.5f, cx + 5f, footY + 0.5f, paint)

        paint.color = 0xFF111827.toInt()
        canvas.drawRect(cx - 3.5f + leg * 0.4f, footY - 6f, cx - 0.5f + leg * 0.4f, footY, paint)
        canvas.drawRect(cx + 0.5f - leg * 0.4f, footY - 6f, cx + 3.5f - leg * 0.4f, footY, paint)

        paint.color = 0xFF18181B.toInt()
        canvas.drawRect(cx - 4.5f, footY - 14f - bob, cx + 4.5f, footY - 6f - bob, paint)
        paint.color = 0xFFFFFFFF.toInt()
        canvas.drawRect(cx - 1.5f, footY - 13.5f - bob, cx + 1.5f, footY - 8f - bob, paint)
        paint.color = 0xFFDC2626.toInt()
        canvas.drawRect(cx - 2f, footY - 13f - bob, cx + 2f, footY - 11.5f - bob, paint)

        paint.color = 0xFFF1C27D.toInt()
        canvas.drawRect(cx - 3.5f, footY - 19f - bob, cx + 3.5f, footY - 14f - bob, paint)
        paint.color = 0xFF0F172A.toInt()
        canvas.drawRect(cx - 2.5f, footY - 17.5f - bob, cx + 2.5f, footY - 15.8f - bob, paint)

        paint.color = 0xFF0F172A.toInt()
        canvas.drawRect(cx - 6f, footY - 20f - bob, cx + 6f, footY - 18.5f - bob, paint)
        canvas.drawRect(cx - 4f, footY - 23.5f - bob, cx + 4f, footY - 19.5f - bob, paint)
        paint.color = 0xFF94A3B8.toInt()
        canvas.drawRect(cx - 4f, footY - 20.8f - bob, cx + 4f, footY - 19.8f - bob, paint)

        val floatY = sin(vip.animTime * 4.5f) * 2.2f
        val bubL = cx - 9f
        val bubR = cx + 9f
        val bubB = footY - 26f + floatY
        val bubT = bubB - 14f

        paint.color = 0xFFC2410C.toInt()
        canvas.drawRect(bubL - 1f, bubT - 1f, bubR + 1f, bubB + 1f, paint)
        paint.color = 0xFFF97316.toInt()
        canvas.drawRect(bubL, bubT, bubR, bubB, paint)
        canvas.drawRect(cx - 2.5f, bubB, cx + 2.5f, bubB + 2.5f, paint)
        canvas.drawRect(cx - 1f, bubB + 2.5f, cx + 1f, bubB + 4f, paint)

        val coinCy = (bubT + bubB) / 2f
        paint.color = 0xFFCA8A04.toInt()
        canvas.drawCircle(cx, coinCy, 5f, paint)
        paint.color = 0xFFFACC15.toInt()
        canvas.drawCircle(cx, coinCy, 4f, paint)
        paint.color = 0xFFFEF08A.toInt()
        canvas.drawRect(cx - 0.8f, coinCy - 2.5f, cx + 0.8f, coinCy + 2.5f, paint)
        canvas.drawRect(cx - 2f, coinCy - 1.5f, cx + 2f, coinCy - 0.5f, paint)
        canvas.drawRect(cx - 2f, coinCy + 0.5f, cx + 2f, coinCy + 1.5f, paint)
    }

    private fun loadSpriteConfig(context: Context?): CharacterSpriteConfig {
        if (context == null) return CharacterSpriteConfig.DEFAULT
        return try {
            val raw = context.assets.open("character_config.json").bufferedReader().use { it.readText() }
            CharacterSpriteConfig.parse(raw)
        } catch (_: Throwable) {
            CharacterSpriteConfig.DEFAULT
        }
    }

    companion object {
        private const val ROLE_RESIDENT = 0
        private const val ROLE_WORKER = 1
        private const val ROLE_BUILDER = 2
        private const val MAX_CACHED_ROOMS = 256
        private const val MAX_CACHED_JOBS = 32
        private const val SPRITE_WORLD_SCALE = 1.35f
    }
}
