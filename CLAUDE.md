# Cook-Book App - Project Notes

> **IMPORTANT**: Keep this file updated when making significant changes to the codebase. This file serves as persistent memory between Claude Code sessions.

## Overview
Digital recipe management system. Store/organize recipes, manage ingredients with aliases, search recipes by available fridge ingredients, manage shopping carts, rate recipes, and import via web scraping. Polish localization throughout.

## Key Architecture

### Entities

#### Recipe
- `id: UUID`, `name: String` (2-300), `description/instruction: MEDIUMTEXT`
- `prepTime`, `cookTime`, `totalTime: Integer` (calculated), `servings`, `totalCalories: Integer`
- `averageRating: Double`, `ratingCount: Integer`, `tags: List<String>` (element collection)
- `favorite: Boolean`, `requiredEquipment: String`, `mainImageUrl: String` (max 1000)
- `sourceUrl: String` (max 300), `deleted`, `modificationDate`
- `recipeIngredients: OneToMany`, `history: OneToMany<HistoryRecipe>`

#### Ingredient
- `id: UUID`, `name: String` (1-200), `originalName: String`, `icon: String`, `category: String`
- Categories: Nabiał, Mięso, Ryby, Warzywa, Owoce, Przyprawy, Zboża, Tłuszcze, Napoje, Słodycze, Inne
- `aliases: OneToMany<IngredientAlias>`

#### RecipeIngredient (Junction)
- `recipe: ManyToOne`, `ingredient: ManyToOne`
- `quantity: Double`, `unit: CulinaryUnit`, `optional: Boolean`, `originalText: String` (max 300)

#### CulinaryUnit (Enum)
- Weight: GRAM, KILOGRAM, DEKAGRAM
- Volume: MILLILITER, LITER, TEASPOON, TABLESPOON, GLASS
- Count: PIECE, PINCH, BUNCH, CLOVE, SLICE, HANDFUL, PACK
- Each has: Polish display name, base type, conversion rate

#### ShoppingCart / ShoppingCartItem
- Cart: `id`, `name`, `archived`, `deleted`, `items: OneToMany`
- Item: `ingredient: ManyToOne`, `quantity`, `unit: CulinaryUnit`, `purchased: Boolean`, `sourceRecipe: ManyToOne`

#### RecipeRating
- `recipe: ManyToOne`, `rating: Integer` (1-5), `comment: String` (max 500)

### Services

#### RecipeService
- `save(Recipe)` — calculates `totalTime = prepTime + cookTime`
- `addRating(UUID, int, String)` — adds rating, recalculates average
- `toggleFavorite(UUID)`, `loadAllTags()`

#### IngredientService
- `findOrCreateByName(String)` — idempotent ingredient creation
- `addAlias(UUID, String)`, `searchByText(String, offset, limit)` — searches names + aliases

#### ShoppingCartService
- `addFromRecipe(UUID cartId, Recipe, double servingMultiplier)` — smart aggregation + unit conversion
- `togglePurchased(cart, itemId)`, `exportToText(cartId)` — plain text checklist

#### RecipeImportService
- Dispatches source content to a pluggable strategy and persists the normalized recipe; `importFromScraped(data)` is an internal helper
- HTML sanitization (allows images + basic formatting)

#### UnitConversionEngine
- `parseUnit(String)` — maps Polish/English text to CulinaryUnit (handles "łyżeczka", "g", "gram", etc.)
- `convert(quantity, from, to)`, `areCompatible(a, b)`, `formatQuantity(quantity, unit)`

#### IngredientNormalizationEngine
- Fuzzy ingredient matching with Jaccard similarity (score >= 0.4)
- `normalize(String)` — exact name → exact alias → fuzzy match
- `tokenize(String)` — strips Polish diacritics, filters noise words (duży, świeży, etc.)
- Polish noise words filtered: articles, prepositions, adjectives

#### RecipeMatchingEngine
- `findMatchingRecipes(List<String> fridge, double minCoverage)` — sorts by matchCount → coverage → rating
- Optional ingredients excluded from matching; returns matched/missing ingredient lists

### Views (Route prefix: `/cook-book/`)

| Route | View | Purpose |
|-------|------|---------|
| `recipes` | AbstractRecipeListView | Recipe grid with image, ratings, tags |
| `recipe-details/{id}` | AbstractRecipeDetailView | Full detail + inline edit + rating + cart |
| `ingredients` | AbstractIngredientListView | Ingredient management with categories |
| `shopping-cart` | AbstractShoppingCartView | Cart management + text export |
| `search` | AbstractRecipeSearchView | Fridge-based recipe discovery |

#### AbstractRecipeDetailView
- Add rating dialog, manage ingredients, add to cart with serving multiplier

#### AbstractRecipeSearchView
- Ingredient chips (Enter to add, click to remove), coverage threshold slider
- Results show: match count, coverage %, matched/missing ingredients

### UI Helpers
- `CookBookUIHelper` — star ratings, category badges, time badges, favorite icons, ingredient chips
- `RecipeComponentHelper` — recipe-specific UI components

## Configuration
- `src/main/resources/autoconfig/Ingredient.yml` — name + category (with predefined values)

## Diet Dashboard

Route: `/cook-book/diet-dashboard`
- `AbstractDietDashboardView` + `DietDashboardView` (concrete in my-tools-app)
- `DietDashboardService` — aggregates DietDay data by DAY/WEEK/MONTH grouping
- Charts (Chart.js via `@JsModule("./diet-chart-component.js")`):
  - **Activity Calories Burned** — `DietActivityChart` (bar)
  - **Net Deficit** — `DietDeficitChart` (bar, green=deficit/red=surplus)
  - **Calorie Intake vs Target vs Effective TDEE** — `DietCalorieChart` (line × 3)
  - **Weight** — `DietWeightChart` (line, only shown when weight data exists)
- Formula: `Net Deficit = Effective TDEE − Consumed`; `Effective TDEE = estimatedDailyKcal + (activityKcal × activityKcalPercent / 100)`
- JS: `cook-book/src/main/resources/META-INF/resources/frontend/diet-chart-component.js`
- Nav button "Dashboard" added to `CookBookPageLayout`

## Important Notes
1. Polish localization: units in Polish, diacritical stripping (ą→a, ł→l, etc.)
2. Smart shopping cart: aggregates duplicate ingredients and converts units
3. Fuzzy ingredient matching handles Polish spelling variations
4. Web scraping: pluggable strategy pattern (AG scraper included)
5. Recipe instructions sanitized to allow safe HTML + images
6. Soft deletes on all entities; audit trail on Recipe via HistoryRecipe
7. Multi-tenancy via `BervanOwnedBaseEntity`

## Body & Health persistence

The private journal uses `health.JournalService` and `JournalRepository`. Roots belong to one authenticated journal. Database UUIDs are generated internally. Device IDs are unique per account and entity type. Plans and sessions keep their own ordered children and embedded exercise snapshots. A session with ended = 0 is the draft. Finishing updates the same row. Daily weight and manual activity settings remain in DietDay.

Hibernate schema update adds the health tables and nullable cursor columns. On the first journal or workout-credit request for an existing account, one transaction imports the old HealthJournal.contents and initializes syncRevision to the pre-import revision. An exception rolls back the import. Contents is retained as a frozen backup and is never the source of subsequent edits. Back up the database before deploying. Deploy the backend before the UI. Do not roll back to the old writer after migration without exporting current relational data first.

GET /api/cook-book/journal assembles a snapshot. PATCH accepts a revision, operation UUID and changed roots, including explicit deletedSessions IDs. An immediate retry returns the prior receipt. A stale change receives HTTP 409. PUT remains for cached clients. SQL sums completed workout kcal per day for the current account and date range. H2 tests in JournalPersistenceTest exercise migration, ownership, retries and child lifecycle.
