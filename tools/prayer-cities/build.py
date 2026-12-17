"""Build the prayer cities file of the app from cities.txt and GeoNames.

cities.txt names each city in English and Arabic; GeoNames (cities15000, CC BY 4.0) gives its coordinates and time
zone, so that neither is typed by hand. The output is a tab-separated file that the app reads at its first prayer
time. Run it after changing cities.txt:

    python3 -I tools/prayer-cities/build.py [--geonames cities15000.txt]

Without --geonames it downloads the GeoNames file.
"""

import argparse
import io
import pathlib
import re
import sys
import urllib.request
import zipfile

HERE = pathlib.Path(__file__).resolve().parent
OUTPUT = HERE.parents[1] / "shared/ui/src/commonMain/composeResources/files/prayer_cities.tsv"
GEONAMES = "https://download.geonames.org/export/dump/cities15000.zip"

# Zones renamed in tzdb whose new name an older phone may not know yet. tzdb keeps the old name as a link, so a
# current phone knows both.
LEGACY_ZONES = {"Europe/Kyiv": "Europe/Kiev"}

# The country shown under a city. Palestine and Western Sahara are named by the reader's own country code, not the
# one GeoNames files a city under.
COUNTRIES = {
    "AE": "الإمارات",
    "AF": "أفغانستان",
    "AL": "ألبانيا",
    "AR": "الأرجنتين",
    "AT": "النمسا",
    "AU": "أستراليا",
    "AZ": "أذربيجان",
    "BA": "البوسنة والهرسك",
    "BD": "بنغلاديش",
    "BE": "بلجيكا",
    "BF": "بوركينا فاسو",
    "BG": "بلغاريا",
    "BH": "البحرين",
    "BN": "بروناي",
    "BR": "البرازيل",
    "CA": "كندا",
    "CD": "الكونغو الديمقراطية",
    "CH": "سويسرا",
    "CI": "ساحل العاج",
    "CL": "تشيلي",
    "CM": "الكاميرون",
    "CN": "الصين",
    "CO": "كولومبيا",
    "CY": "قبرص",
    "CZ": "التشيك",
    "DE": "ألمانيا",
    "DJ": "جيبوتي",
    "DK": "الدنمارك",
    "DZ": "الجزائر",
    "EG": "مصر",
    "EH": "المغرب",
    "ER": "إريتريا",
    "ES": "إسبانيا",
    "ET": "إثيوبيا",
    "FI": "فنلندا",
    "FR": "فرنسا",
    "GB": "المملكة المتحدة",
    "GE": "جورجيا",
    "GH": "غانا",
    "GM": "غامبيا",
    "GN": "غينيا",
    "GR": "اليونان",
    "GY": "غيانا",
    "HK": "الصين",
    "HU": "المجر",
    "ID": "إندونيسيا",
    "IE": "أيرلندا",
    "IL": "فلسطين",
    "IN": "الهند",
    "IQ": "العراق",
    "IR": "إيران",
    "IS": "آيسلندا",
    "IT": "إيطاليا",
    "JO": "الأردن",
    "JP": "اليابان",
    "KE": "كينيا",
    "KG": "قيرغيزستان",
    "KH": "كمبوديا",
    "KM": "جزر القمر",
    "KR": "كوريا الجنوبية",
    "KW": "الكويت",
    "KZ": "كازاخستان",
    "LB": "لبنان",
    "LK": "سريلانكا",
    "LR": "ليبيريا",
    "LY": "ليبيا",
    "MA": "المغرب",
    "MG": "مدغشقر",
    "MK": "مقدونيا الشمالية",
    "ML": "مالي",
    "MM": "ميانمار",
    "MR": "موريتانيا",
    "MU": "موريشيوس",
    "MV": "جزر المالديف",
    "MX": "المكسيك",
    "MY": "ماليزيا",
    "MZ": "موزمبيق",
    "NE": "النيجر",
    "NG": "نيجيريا",
    "NL": "هولندا",
    "NO": "النرويج",
    "NZ": "نيوزيلندا",
    "OM": "عُمان",
    "PE": "بيرو",
    "PH": "الفلبين",
    "PK": "باكستان",
    "PL": "بولندا",
    "PS": "فلسطين",
    "PT": "البرتغال",
    "QA": "قطر",
    "RO": "رومانيا",
    "RS": "صربيا",
    "RU": "روسيا",
    "RW": "رواندا",
    "SA": "السعودية",
    "SD": "السودان",
    "SE": "السويد",
    "SG": "سنغافورة",
    "SL": "سيراليون",
    "SN": "السنغال",
    "SO": "الصومال",
    "SR": "سورينام",
    "SS": "جنوب السودان",
    "SY": "سوريا",
    "TD": "تشاد",
    "TG": "توغو",
    "TH": "تايلاند",
    "TJ": "طاجيكستان",
    "TM": "تركمانستان",
    "TN": "تونس",
    "TR": "تركيا",
    "TT": "ترينيداد وتوباغو",
    "TZ": "تنزانيا",
    "UA": "أوكرانيا",
    "UG": "أوغندا",
    "US": "الولايات المتحدة",
    "UZ": "أوزبكستان",
    "VE": "فنزويلا",
    "VN": "فيتنام",
    "XK": "كوسوفو",
    "YE": "اليمن",
    "ZA": "جنوب أفريقيا",
    "ZW": "زيمبابوي",
}


def geonames(path):
    if path:
        return pathlib.Path(path).read_text(encoding="utf-8")
    with urllib.request.urlopen(GEONAMES) as response:
        data = response.read()
    with zipfile.ZipFile(io.BytesIO(data)) as archive:
        return archive.read("cities15000.txt").decode("utf-8")


def index(text):
    """Every city under each of its names, in lower case."""
    places = {}
    for line in text.splitlines():
        row = line.split("\t")
        names = {row[1], row[2], *row[3].split(",")}
        place = {
            "country": row[8],
            "lat": float(row[4]),
            "lon": float(row[5]),
            "zone": row[17],
            "population": int(row[14] or 0),
            "english": row[2],
        }
        for name in names:
            if name:
                places.setdefault(name.casefold(), []).append(place)
    return places


def main():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--geonames", help="a local copy of cities15000.txt")
    args = parser.parse_args()
    places = index(geonames(args.geonames))
    rows, ids, missing = [], set(), []
    for line in (HERE / "cities.txt").read_text(encoding="utf-8").splitlines():
        if not line.strip() or line.startswith("#"):
            continue
        name, codes, arabic, *rest = line.split("|")
        countries = codes.split(",")
        city_id = rest[0] if rest else re.sub(r"[^A-Za-z]", "", name)
        if city_id in ids:
            sys.exit(f"Duplicate id {city_id}")
        ids.add(city_id)
        found = [p for p in places.get(name.casefold(), []) if p["country"] in countries]
        if not found:
            missing.append(line)
            continue
        place = max(found, key=lambda p: p["population"])
        # The search also finds the spelling of cities.txt and the id, «Mecca» as well as GeoNames' «Makkah».
        aliases = " ".join(dict.fromkeys([name, place["english"], city_id]))
        rows.append(
            "\t".join(
                [
                    city_id,
                    arabic,
                    COUNTRIES[countries[0]],
                    countries[0],
                    f"{place['lat']:.4f}",
                    f"{place['lon']:.4f}",
                    LEGACY_ZONES.get(place["zone"], place["zone"]),
                    aliases,
                ]
            )
        )
    if missing:
        sys.exit("Not in GeoNames:\n" + "\n".join(missing))
    header = "# Generated by tools/prayer-cities/build.py from cities.txt and GeoNames (CC BY 4.0). Do not edit.\n"
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    OUTPUT.write_text(header + "\n".join(rows) + "\n", encoding="utf-8")
    print(f"{len(rows)} cities written to {OUTPUT.relative_to(HERE.parents[1])}")


if __name__ == "__main__":
    main()
