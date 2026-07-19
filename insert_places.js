const fs = require('fs');
const path = require('path');

// Encontra todos os arquivos JSON
const artifactDir = path.join(process.env.HOME || process.env.USERPROFILE, '.zcode/cli/artifacts/sess_342efdcc-978f-4b48-b3ab-9f6e8f4d6ef1');

const jsonFiles = fs.readdirSync(artifactDir)
    .filter(f => f.endsWith('.json'))
    .map(f => path.join(artifactDir, f));

console.log(`Encontrados ${jsonFiles.length} arquivos JSON`);

const allPlaces = {};

for (const filepath of jsonFiles) {
    try {
        const data = JSON.parse(fs.readFileSync(filepath, 'utf8'));
        if (data.results) {
            for (const place of data.results) {
                const placeId = place.place_id;
                if (placeId && !allPlaces[placeId]) {
                    allPlaces[placeId] = place;
                }
            }
            console.log(`  ${path.basename(filepath)}: ${data.results.length} results`);
        }
    } catch (e) {
        console.log(`  Pulando ${path.basename(filepath)}: ${e.message}`);
    }
}

const total = Object.keys(allPlaces).length;
console.log(`\nTotal de lugares únicos: ${total}`);

// Gerar SQL
const placesValues = [];
const typesValues = [];
const photosValues = [];

function esc(str) {
    if (str === null || str === undefined) return 'NULL';
    if (typeof str === 'boolean') return str ? 'TRUE' : 'FALSE';
    if (typeof str === 'number') return String(str);
    return `'${String(str).replace(/'/g, "''")}'`;
}

for (const [placeId, place] of Object.entries(allPlaces)) {
    const name = place.name || '';
    const businessStatus = place.business_status || '';
    const icon = place.icon || '';
    const iconBg = place.icon_background_color || '';
    const iconMask = place.icon_mask_base_uri || '';
    const phone = place.international_phone_number || '';
    const lat = place.geometry?.location?.lat ?? 'NULL';
    const lng = place.geometry?.location?.lng ?? 'NULL';
    const rating = place.rating ?? 'NULL';
    const totalReviews = place.user_ratings_total ?? 'NULL';
    const vicinity = place.vicinity || '';
    const openNow = place.opening_hours?.open_now ?? 'NULL';

    placesValues.push(
        `(${esc(placeId)}, ${esc(name)}, ${esc(businessStatus)}, ${esc(icon)}, ${esc(iconBg)}, ` +
        `${esc(iconMask)}, ${esc(phone)}, ${lat}, ${lng}, ${rating}, ${totalReviews}, ` +
        `${esc(vicinity)}, ${openNow === true ? 'TRUE' : (openNow === false ? 'FALSE' : 'NULL')})`
    );

    for (const t of place.types || []) {
        typesValues.push(`(${esc(placeId)}, ${esc(t)})`);
    }

    for (const photo of place.photos || []) {
        const ref = photo.photo_reference || '';
        const h = photo.height ?? 'NULL';
        const w = photo.width ?? 'NULL';
        const attribs = JSON.stringify(photo.html_attributions || []);
        photosValues.push(`(${esc(placeId)}, ${esc(ref)}, ${h}, ${w}, ${esc(attribs)})`);
    }
}

// Monta SQL
const sqlLines = [];

if (placesValues.length > 0) {
    sqlLines.push('-- Inserir places');
    for (let i = 0; i < placesValues.length; i += 50) {
        const batch = placesValues.slice(i, i + 50).join(', ');
        sqlLines.push(
            `INSERT INTO places (place_id, name, business_status, icon, icon_background_color, ` +
            `icon_mask_base_uri, international_phone_number, latitude, longitude, rating, ` +
            `user_ratings_total, vicinity, open_now) VALUES ${batch} ` +
            `ON CONFLICT (place_id) DO UPDATE SET ` +
            `name = EXCLUDED.name, business_status = EXCLUDED.business_status, ` +
            `icon = EXCLUDED.icon, icon_background_color = EXCLUDED.icon_background_color, ` +
            `icon_mask_base_uri = EXCLUDED.icon_mask_base_uri, ` +
            `international_phone_number = EXCLUDED.international_phone_number, ` +
            `latitude = EXCLUDED.latitude, longitude = EXCLUDED.longitude, ` +
            `rating = EXCLUDED.rating, user_ratings_total = EXCLUDED.user_ratings_total, ` +
            `vicinity = EXCLUDED.vicinity, open_now = EXCLUDED.open_now, ` +
            `updated_at = NOW();`
        );
    }
}

if (typesValues.length > 0) {
    sqlLines.push('\n-- Inserir place_types');
    for (let i = 0; i < typesValues.length; i += 50) {
        const batch = typesValues.slice(i, i + 50).join(', ');
        sqlLines.push(
            `INSERT INTO place_types (place_id, type) VALUES ${batch} ` +
            `ON CONFLICT (place_id, type) DO NOTHING;`
        );
    }
}

if (photosValues.length > 0) {
    sqlLines.push('\n-- Inserir place_photos');
    for (let i = 0; i < photosValues.length; i += 50) {
        const batch = photosValues.slice(i, i + 50).join(', ');
        sqlLines.push(
            `INSERT INTO place_photos (place_id, photo_reference, height, width, html_attributions) VALUES ${batch};`
        );
    }
}

const sql = sqlLines.join('\n');
const outputPath = path.join(__dirname, 'insert_places.sql');
fs.writeFileSync(outputPath, sql, 'utf8');

console.log(`\nSQL gerado: ${outputPath}`);
console.log(`  Places: ${placesValues.length} registros`);
console.log(`  Types: ${typesValues.length} registros`);
console.log(`  Photos: ${photosValues.length} registros`);
console.log(`  Tamanho do SQL: ${sql.length} caracteres`);
