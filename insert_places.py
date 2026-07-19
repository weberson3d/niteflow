import json
import os
import glob

# Encontra todos os arquivos JSON das chamadas da API
artifact_dir = os.path.expanduser("~/.zcode/cli/artifacts/sess_342efdcc-978f-4b48-b3ab-9f6e8f4d6ef1")
json_files = glob.glob(os.path.join(artifact_dir, "*.json"))

print(f"Encontrados {len(json_files)} arquivos JSON")

all_places = {}

for filepath in json_files:
    with open(filepath, "r", encoding="utf-8") as f:
        try:
            data = json.load(f)
            if "results" in data:
                for place in data["results"]:
                    place_id = place.get("place_id")
                    if place_id and place_id not in all_places:
                        all_places[place_id] = place
            print(f"  {os.path.basename(filepath)}: {len(data.get('results', []))} results")
        except json.JSONDecodeError:
            print(f"  Pulando {os.path.basename(filepath)}: não é JSON válido")

print(f"\nTotal de lugares únicos: {len(all_places)}")

# Gerar SQL de inserção
places_values = []
types_values = []
photos_values = []

for place_id, place in all_places.items():
    name = place.get("name", "").replace("'", "''")
    business_status = place.get("business_status", "")
    icon = place.get("icon", "")
    icon_bg = place.get("icon_background_color", "")
    icon_mask = place.get("icon_mask_base_uri", "")
    phone = place.get("international_phone_number", "")
    lat = place.get("geometry", {}).get("location", {}).get("lat")
    lng = place.get("geometry", {}).get("location", {}).get("lng")
    rating = place.get("rating")
    total_reviews = place.get("user_ratings_total")
    vicinity = place.get("vicinity", "").replace("'", "''")
    open_now = place.get("opening_hours", {}).get("open_now")

    places_values.append(
        f"('{place_id}', '{name}', '{business_status}', '{icon}', '{icon_bg}', "
        f"'{icon_mask}', '{phone}', {lat}, {lng}, {rating}, {total_reviews}, "
        f"'{vicinity}', {open_now})"
    )

    # Tipos
    for t in place.get("types", []):
        t_escaped = t.replace("'", "''")
        types_values.append(f"('{place_id}', '{t_escaped}')")

    # Fotos
    for photo in place.get("photos", []):
        ref = photo.get("photo_reference", "").replace("'", "''")
        h = photo.get("height")
        w = photo.get("width")
        attribs = json.dumps(photo.get("html_attributions", [])).replace("'", "''")
        photos_values.append(f"('{place_id}', '{ref}', {h}, {w}, '{attribs}')")

# Monta o SQL completo
sql_lines = []

# UPSERT de places
if places_values:
    sql_lines.append("-- Inserir places")
    for i in range(0, len(places_values), 50):
        batch = places_values[i:i+50]
        sql_lines.append(
            "INSERT INTO places (place_id, name, business_status, icon, icon_background_color, "
            "icon_mask_base_uri, international_phone_number, latitude, longitude, rating, "
            "user_ratings_total, vicinity, open_now) VALUES "
            + ", ".join(batch)
            + " ON CONFLICT (place_id) DO UPDATE SET "
            "name = EXCLUDED.name, business_status = EXCLUDED.business_status, "
            "icon = EXCLUDED.icon, icon_background_color = EXCLUDED.icon_background_color, "
            "icon_mask_base_uri = EXCLUDED.icon_mask_base_uri, "
            "international_phone_number = EXCLUDED.international_phone_number, "
            "latitude = EXCLUDED.latitude, longitude = EXCLUDED.longitude, "
            "rating = EXCLUDED.rating, user_ratings_total = EXCLUDED.user_ratings_total, "
            "vicinity = EXCLUDED.vicinity, open_now = EXCLUDED.open_now, "
            "updated_at = NOW();"
        )

# Inserir types (remove duplicados antes)
if types_values:
    sql_lines.append("\n-- Inserir place_types")
    for i in range(0, len(types_values), 50):
        batch = types_values[i:i+50]
        sql_lines.append(
            "INSERT INTO place_types (place_id, type) VALUES "
            + ", ".join(batch)
            + " ON CONFLICT (place_id, type) DO NOTHING;"
        )

# Inserir photos
if photos_values:
    sql_lines.append("\n-- Inserir place_photos")
    for i in range(0, len(photos_values), 50):
        batch = photos_values[i:i+50]
        sql_lines.append(
            "INSERT INTO place_photos (place_id, photo_reference, height, width, html_attributions) VALUES "
            + ", ".join(batch)
            + ";"
        )

sql_content = "\n".join(sql_lines)

output_path = os.path.join(os.path.dirname(__file__), "insert_places.sql")
with open(output_path, "w", encoding="utf-8") as f:
    f.write(sql_content)

print(f"\nSQL gerado: {output_path}")
print(f"  Places: {len(places_values)} registros")
print(f"  Types: {len(types_values)} registros")
print(f"  Photos: {len(photos_values)} registros")
print(f"  Tamanho do SQL: {len(sql_content)} caracteres")
