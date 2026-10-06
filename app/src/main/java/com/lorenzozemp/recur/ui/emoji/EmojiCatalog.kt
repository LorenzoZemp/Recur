package com.lorenzozemp.recur.ui.emoji

import androidx.annotation.StringRes
import com.lorenzozemp.recur.R

/** One emoji choice: a stable id, the glyph, and the name TalkBack reads. */
data class EmojiOption(val id: String, val glyph: String, @param:StringRes val nameRes: Int)

/** The emoji picker's categories. "All" is every other category in order. */
enum class EmojiCategory(@param:StringRes val titleRes: Int) {
    All(R.string.emoji_category_all),
    Entertainment(R.string.emoji_category_entertainment),
    Music(R.string.emoji_category_music),
    Shopping(R.string.emoji_category_shopping),
    FoodAndDrink(R.string.emoji_category_food_and_drink),
    Travel(R.string.emoji_category_travel),
    Lifestyle(R.string.emoji_category_lifestyle),
    WorkAndTechnology(R.string.emoji_category_work_and_technology),
    Nature(R.string.emoji_category_nature);

    val options: List<EmojiOption>
        get() = when (this) {
            // A glyph listed in two categories appears once on the All page.
            All -> entries.filter { it != All }.flatMap { it.options }.distinctBy { it.glyph }
            Entertainment -> listOf(
                EmojiOption("entertainment-camera", "🎥", R.string.emoji_entertainment_camera),
                EmojiOption("entertainment-popcorn", "🍿", R.string.emoji_entertainment_popcorn),
                EmojiOption("entertainment-ticket", "🎟️", R.string.emoji_entertainment_ticket),
                EmojiOption("entertainment-theater", "🎭", R.string.emoji_entertainment_theater),
                EmojiOption("entertainment-arcade", "🕹️", R.string.emoji_entertainment_arcade),
                EmojiOption("entertainment-dice", "🎲", R.string.emoji_entertainment_dice),
                EmojiOption("entertainment-film", "🎞️", R.string.emoji_entertainment_film),
                EmojiOption("entertainment-television", "📺", R.string.emoji_entertainment_television),
                EmojiOption("entertainment-movies", "🎬", R.string.emoji_entertainment_movies),
                EmojiOption("entertainment-games", "🎮", R.string.emoji_entertainment_games),
                EmojiOption("entertainment-books", "📚", R.string.emoji_entertainment_books),
                EmojiOption("entertainment-news", "📰", R.string.emoji_entertainment_news),
            )
            Music -> listOf(
                EmojiOption("music-headphones", "🎧", R.string.emoji_music_headphones),
                EmojiOption("music-microphone", "🎤", R.string.emoji_music_microphone),
                EmojiOption("music-guitar", "🎸", R.string.emoji_music_guitar),
                EmojiOption("music-piano", "🎹", R.string.emoji_music_piano),
                EmojiOption("music-violin", "🎻", R.string.emoji_music_violin),
                EmojiOption("music-notes", "🎶", R.string.emoji_music_notes),
                EmojiOption("music-drum", "🥁", R.string.emoji_music_drum),
                EmojiOption("music-note", "🎵", R.string.emoji_music_note),
            )
            Shopping -> listOf(
                EmojiOption("shopping-cart", "🛒", R.string.emoji_shopping_cart),
                EmojiOption("shopping-card", "💳", R.string.emoji_shopping_card),
                EmojiOption("shopping-package", "📦", R.string.emoji_shopping_package),
                EmojiOption("shopping-gift", "🎁", R.string.emoji_shopping_gift),
                EmojiOption("shopping-clothing", "👗", R.string.emoji_shopping_clothing),
                EmojiOption("shopping-shoes", "👟", R.string.emoji_shopping_shoes),
                EmojiOption("shopping-beauty", "🧴", R.string.emoji_shopping_beauty),
                EmojiOption("shopping-bags", "🛍️", R.string.emoji_shopping_bags),
            )
            FoodAndDrink -> listOf(
                EmojiOption("food-pizza", "🍕", R.string.emoji_food_pizza),
                EmojiOption("food-coffee", "☕️", R.string.emoji_food_coffee),
                EmojiOption("food-restaurant", "🍽️", R.string.emoji_food_restaurant),
                EmojiOption("food-ramen", "🍜", R.string.emoji_food_ramen),
                EmojiOption("food-salad", "🥗", R.string.emoji_food_salad),
                EmojiOption("food-apple", "🍎", R.string.emoji_food_apple),
                EmojiOption("food-wine", "🍷", R.string.emoji_food_wine),
                EmojiOption("food-burger", "🍔", R.string.emoji_food_burger),
            )
            Travel -> listOf(
                EmojiOption("travel-airplane", "✈️", R.string.emoji_travel_airplane),
                EmojiOption("travel-car", "🚗", R.string.emoji_travel_car),
                EmojiOption("travel-train", "🚆", R.string.emoji_travel_train),
                EmojiOption("travel-bus", "🚌", R.string.emoji_travel_bus),
                EmojiOption("travel-bicycle", "🚲", R.string.emoji_travel_bicycle),
                EmojiOption("travel-hotel", "🏨", R.string.emoji_travel_hotel),
                EmojiOption("travel-beach", "🏖️", R.string.emoji_travel_beach),
            )
            Lifestyle -> listOf(
                EmojiOption("lifestyle-meditation", "🧘", R.string.emoji_lifestyle_meditation),
                EmojiOption("lifestyle-yoga", "🧘‍♀️", R.string.emoji_lifestyle_yoga),
                EmojiOption("lifestyle-health", "💊", R.string.emoji_lifestyle_health),
                EmojiOption("lifestyle-home", "🏠", R.string.emoji_lifestyle_home),
                EmojiOption("lifestyle-pet", "🐶", R.string.emoji_lifestyle_pet),
                EmojiOption("lifestyle-family", "👨‍👩‍👧‍👦", R.string.emoji_lifestyle_family),
                EmojiOption("lifestyle-star", "⭐️", R.string.emoji_lifestyle_star),
                EmojiOption("lifestyle-fitness", "🏋️", R.string.emoji_lifestyle_fitness),
            )
            WorkAndTechnology -> listOf(
                EmojiOption("work-laptop", "💻", R.string.emoji_work_laptop),
                EmojiOption("work-phone", "📱", R.string.emoji_work_phone),
                EmojiOption("work-desktop", "🖥️", R.string.emoji_work_desktop),
                EmojiOption("work-settings", "⚙️", R.string.emoji_work_settings),
                EmojiOption("work-tools", "🛠️", R.string.emoji_work_tools),
                EmojiOption("work-education", "🎓", R.string.emoji_work_education),
                EmojiOption("work-receipt", "🧾", R.string.emoji_work_receipt),
                EmojiOption("work-cloud", "☁️", R.string.emoji_work_cloud),
            )
            Nature -> listOf(
                EmojiOption("nature-leaf", "🌿", R.string.emoji_nature_leaf),
                EmojiOption("nature-seedling", "🌱", R.string.emoji_nature_seedling),
                EmojiOption("nature-sun", "☀️", R.string.emoji_nature_sun),
                EmojiOption("nature-moon", "🌙", R.string.emoji_nature_moon),
                EmojiOption("nature-rainbow", "🌈", R.string.emoji_nature_rainbow),
                EmojiOption("nature-ocean", "🌊", R.string.emoji_nature_ocean),
                EmojiOption("nature-mountain", "🏔️", R.string.emoji_nature_mountain),
            )
        }
}
