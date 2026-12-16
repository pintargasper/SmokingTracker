from dataclasses import dataclass
from datetime import datetime, timedelta
from pathlib import Path
from random import randint, choice, choices, gauss
from json import load, dump
import re

PROJECT_ROOT = Path(__file__).resolve().parents[2]
ROOT = Path(__file__).resolve().parent

ACHIEVEMENTS_FILE = (PROJECT_ROOT / "app" / "src" / "main" / "res" / "raw" / "achievements.json")

OUTPUT_FOLDER = ROOT / "dummy_data"
OUTPUT_FOLDER.mkdir(exist_ok=True)
OUTPUT_FILE = OUTPUT_FOLDER / "dummy_data.json"

DAYS = 360
AVERAGE_CIGARETTES_PER_DAY = (8, 25)
SMOKE_FREE_PROBABILITY = 2
LENT_PROBABILITY = 2
MONTHLY_MIN_GAP = 4
DAILY_VARIATION = 2.5
SECONDS_IN_DAY = 60 * 60 * 24
DATE_FORMAT = "%Y-%m-%dT%H:%M:%S"

TRIGGER_TYPES = {
    "STRESS": 5,
    "COFFEE": 20,
    "ALCOHOL": 8,
    "BOREDOM": 15,
    "SOCIAL": 15,
    "AFTER_MEAL": 10,
    "HABIT": 25,
    "NO_REASON": 2
}

@dataclass
class Statistics:
    history: int = 0
    achievements: int = 0
    costs: int = 0
    notes: int = 0
    triggers: int = 0

    def summary(
        self
    ) -> None:
        print("\n".join((
            "",
            "=" * 60,
            "SUMMARY",
            "=" * 60,
            f"History records:    {self.history}",
            f"Achievements:       {self.achievements}",
            f"Cost records:       {self.costs}",
            f"Notes:              {self.notes}",
            f"Triggers:           {self.triggers}",
            "",
            f"Output file:        {OUTPUT_FILE}",
            "=" * 60,
            "Dummy data generation completed successfully.",
            "=" * 60
        )))


def get_database_version() -> int:
    database_files = list(PROJECT_ROOT.rglob("AppDatabase.kt"))

    if not database_files:
        raise FileNotFoundError("AppDatabase.kt was not found in the project.")

    if len(database_files) > 1:
        raise RuntimeError("Multiple AppDatabase.kt files found. " "Cannot determine the correct database version.")
    content = database_files[0].read_text(encoding="utf-8")
    match = re.search(r"\bconst\s+val\s+VERSION\s*=\s*(\d+)", content)

    if not match:
        raise ValueError("DATABASE VERSION was not found in AppDatabase.kt.")
    return int(match.group(1))


def format_datetime(
    value: datetime
) -> str:
    """Format datetime in the format expected by Android LocalDateTime."""
    return value.strftime(DATE_FORMAT)


def generate_monthly_averages(
    start_date: datetime,
    end_date: datetime
) -> dict[tuple[int, int], int]:
    minimum, maximum = AVERAGE_CIGARETTES_PER_DAY
    averages: dict[tuple[int, int], int] = {}
    previous_average: int | None = None
    current = start_date.replace(day=1)

    while current <= end_date:
        candidates = list(range(minimum, maximum + 1))
        if previous_average is not None:
            candidates = [value for value in candidates if abs(value - previous_average) >= MONTHLY_MIN_GAP]

        average = choice(candidates)
        averages[(current.year, current.month)] = average
        previous_average = average

        if current.month == 12:
            current = current.replace(year=current.year + 1, month=1)
        else:
            current = current.replace(month=current.month + 1)
    return averages


def generate_cigarette_count(
    monthly_average: int
) -> int:
    minimum, maximum = AVERAGE_CIGARETTES_PER_DAY
    count = round(gauss(monthly_average, DAILY_VARIATION))
    return max(minimum, min(maximum, count))


def generate_history_day(
    date: datetime,
    monthly_average: int,
    end_time: datetime | None = None,
    last_day: bool = False
) -> list[dict]:
    start_time = date.replace(hour=7, minute=randint(0, 30), second=randint(0, 59), microsecond=0)
    end_time = end_time or date.replace(hour=23, minute=59, second=59, microsecond=0)

    if not last_day and randint(1, 100) <= SMOKE_FREE_PROBABILITY:
        return []

    cigarettes = generate_cigarette_count(monthly_average=monthly_average)
    history = []
    current_time = start_time
    interval_ranges = [(10, 25), (25, 45), (45, 70), (70, 110),  (110, 180)]
    interval_weights = [35, 30, 20, 10, 5]

    while len(history) < cigarettes and current_time <= end_time:
        history.append({
            "isLent": randint(1, 100) <= LENT_PROBABILITY,
            "createdAt": current_time,
            "trigger": choices(list(TRIGGER_TYPES.keys()), weights=list(TRIGGER_TYPES.values()), k=1)[0]
        })

        remaining = cigarettes - len(history)
        if remaining == 0:
            break

        remaining_minutes = int((end_time - current_time).total_seconds() / 60)
        if remaining_minutes <= 0:
            break

        minimum_interval = 10
        maximum_interval = max(minimum_interval, remaining_minutes // remaining)
        
        interval_min, interval_max = choices(interval_ranges, weights=interval_weights, k=1)[0]
        interval_min = min(interval_min, maximum_interval)
        interval_max = min(interval_max, maximum_interval)

        if interval_min > interval_max:
            interval_min = interval_max

        interval = randint(interval_min, interval_max)
        current_time += timedelta(minutes=interval, seconds=randint(0, 59))
    return history


def get_duration(
    value: int, 
    unit: str
) -> timedelta:
    return {
        "DAYS": timedelta(days=value),
        "WEEKS": timedelta(weeks=value),
        "MONTHS": timedelta(days=value * 30),
        "YEARS": timedelta(days=value * 365)
    }[unit]


def update_last_achieved(
    achievement: dict, 
    achieved_at: datetime
) -> None:
    last_achieved = achievement["lastAchieved"]
    if last_achieved is None or achieved_at > last_achieved:
        achievement["lastAchieved"] = achieved_at


def get_last_completed_sunday(
    date: datetime
) -> datetime:
    return date - timedelta(days=(date.weekday() + 1) % 7)


def get_dataset_end_time() -> datetime:
    now = datetime.now().replace(hour=0, minute=0, second=0, microsecond=0)
    return get_last_completed_sunday(now).replace(hour=19, minute=30)


def generate_history() -> list[dict]:
    history = []

    end_date = get_dataset_end_time()
    start_date = end_date.replace(hour=0) - timedelta(days=DAYS - 1)
    monthly_averages = generate_monthly_averages(start_date=start_date, end_date=end_date)

    for day in range(DAYS):
        date = start_date + timedelta(days=day)
        monthly_average = monthly_averages[(date.year, date.month)]
        end_time = (end_date if date.date() == end_date.date() else None)
        history.extend(
            generate_history_day(
                date=date,
                monthly_average=monthly_average,
                end_time=end_time,
                last_day=date.date() == end_date.date()
            )
        )
    history.sort(key=lambda item: item["createdAt"])

    result = []
    previous_time = None

    for index, entry in enumerate(history, start=1):
        created_at = entry["createdAt"]
        interval = None
        if previous_time is not None:
            interval = int((created_at - previous_time).total_seconds())
        result.append({
            "id": index,
            "isLent": entry["isLent"],
            "createdAt": format_datetime(created_at),
            "timerLabel": created_at.strftime("%H:%M"),
            "trigger": entry["trigger"],
            "interval": interval
        })
        previous_time = created_at
    return result


def generate_achievements(history: list[dict]) -> list[dict]:
    with ACHIEVEMENTS_FILE.open("r", encoding="utf-8") as file:
        data = load(file)

    achievements = [
        {
            "id": index,
            "image": item["icon"],
            "value": item["value"],
            "title": item["title"],
            "message": item["message"],
            "times": 0,
            "lastAchieved": None,
            "reset": True,
            "notify": True,
            "category": category,
            "unit": item.get("unit", "CIGARETTES")
        }
        for index, (category, item) in enumerate(
            ((category, item) for category, items in data.items() for item in items), start=1
        )
    ]

    timestamps = sorted(datetime.strptime(entry["createdAt"], DATE_FORMAT) for entry in history)
    if not timestamps:
        return achievements

    end_time = get_dataset_end_time()
    average_cigarettes_per_day = (len(timestamps) / max((end_time - timestamps[0]).total_seconds() / SECONDS_IN_DAY, 1))
    
    periods = list(zip(timestamps, timestamps[1:]))
    periods.append((timestamps[-1], end_time))

    for achievement in achievements:
        threshold = achievement["value"]
        match achievement["category"]:
            case "SMOKE_FREE_TIME":
                duration = get_duration(threshold, achievement["unit"])
                for start, end in periods:
                    if end - start >= duration:
                        achievement["times"] += 1
                        update_last_achieved(achievement, start + duration)
                achievement["reset"] = (end_time - timestamps[-1] < duration)
            case "CIGARETTES_AVOIDED":
                for start, end in periods:
                    smoke_free_days = ((end - start).total_seconds() / SECONDS_IN_DAY)
                    cigarettes_avoided = (smoke_free_days * average_cigarettes_per_day)

                    if cigarettes_avoided >= threshold:
                        achievement["times"] += 1
                        update_last_achieved(achievement, start + timedelta(days=threshold / average_cigarettes_per_day))
                current_cigarettes_avoided = (
                    (end_time - timestamps[-1]).total_seconds()
                    / SECONDS_IN_DAY
                    * average_cigarettes_per_day
                )
                achievement["reset"] = (current_cigarettes_avoided < threshold)

    for achievement in achievements:
        if achievement["lastAchieved"] is not None:
            achievement["lastAchieved"] = format_datetime(achievement["lastAchieved"])
    return achievements


def generate_costs() -> list[dict]:
    end_date = get_dataset_end_time()
    start_date = end_date.replace(hour=0) - timedelta()
    prices = [0.18, 0.20, 0.21, 0.22, 0.23, 0.24, 0.26, 0.28, 0.30]

    costs = []
    current_start = start_date

    while current_start < end_date:
        remaining_seconds = int((end_date - current_start).total_seconds())
        if remaining_seconds <= 30 * SECONDS_IN_DAY:
            current_end = end_date
        else:
            interval_seconds = randint(30 * SECONDS_IN_DAY, min(120 * SECONDS_IN_DAY, remaining_seconds))
            current_end = current_start + timedelta(seconds=interval_seconds)

        costs.append({
            "id": len(costs) + 1,
            "startDate": format_datetime(current_start),
            "endDate": format_datetime(current_end),
            "price": choice(prices)
        })
        current_start = current_end + timedelta(seconds=1)
    return costs


def generate_notes() -> list[dict]:
    templates = [
        {
            "title": "Daily smoking habits",
            "content": (
                "Today was a fairly regular day. I noticed that I tend "
                "to smoke more during the afternoon, especially when "
                "I am working or feeling stressed."
            ),
            "mood": 3
        },
        {
            "title": "A better day",
            "content": (
                "I smoked less than usual today. The longest break "
                "was in the afternoon, and it was easier than expected "
                "to avoid smoking."
            ),
            "mood": 4
        },
        {
            "title": "Weekend",
            "content": (
                "Smoking was more frequent today because I spent "
                "more time with friends. Most cigarettes were smoked "
                "in the evening."
            ),
            "mood": 5
        },
        {
            "title": "Trying to reduce",
            "content": (
                "I am trying to gradually reduce my daily consumption. "
                "The morning was easy, but I had more cravings later "
                "in the day."
            ),
            "mood": 2
        },
        {
            "title": "Good progress",
            "content": (
                "Today went well. I managed to keep longer intervals "
                "between cigarettes and felt that I had more control "
                "over my smoking."
            ),
            "mood": 4
        }
    ]

    notes = []
    end_time = get_dataset_end_time()

    for template in templates:
        created_at = end_time - timedelta(
            days=randint(0, DAYS - 1),
            hours=randint(0, 23),
            minutes=randint(0, 59),
            seconds=randint(0, 59)
        )
        updated_at = min(created_at + timedelta(minutes=randint(1, 60)), end_time)
        notes.append({
            "id": len(notes) + 1,
            **template,
            "createdAt": format_datetime(created_at),
            "updatedAt": format_datetime(updated_at)
        })
    return sorted(notes, key=lambda item: item["createdAt"])


def generate_settings() -> dict:
    return {
        "id": 0,
        "theme": 1,
        "language": "en",
        "frequency": randint(0, 2),
        "currency": "€",
        "customCurrency": "",
        "dayEndMinutes": 0,
        "elapsedTimeWarningMinutes": 420,
        "colorScheme": "SYSTEM",
        "startPage": "HOME",
        "defaultTrigger": "NO_REASON",
        "showIntervalLabel": True,
        "graphStyle": "ADVANCED",
        "animateGraph": True,
        "zeroValuesGraph": True
    }


def generate_notifications() -> dict:
    return {
        "id": 0,
        "system": choice([True, False]),
        "achievements": choice([True, False]),
        "progress": choice([True, False])
    }


def generate_triggers(
    history: list[dict]
) -> list[dict]:
    counts = {
        trigger: 0
        for trigger in TRIGGER_TYPES
    }

    for entry in history:
        counts[entry["trigger"]] += 1

    total = len(history)
    triggers = []

    for index, trigger in enumerate(TRIGGER_TYPES, start=1):
        value = counts[trigger]
        percent = round(value / total * 100, 2) if total > 0 else 0.0
        triggers.append({
            "id": index,
            "type": trigger,
            "value": value,
            "percent": percent
        })
    return triggers


def export_to_json(
    data: dict
) -> None:
    with OUTPUT_FILE.open("w", encoding="utf-8") as file:
        dump(data, file, ensure_ascii=False, indent=2)


def main() -> None:
    print("\n".join((
        "=" * 60,
        "DUMMY DATA GENERATOR",
        "=" * 60,
        "",
        f"Project:  {PROJECT_ROOT}",
        f"Output:   {OUTPUT_FILE}"
    )))

    history = generate_history()
    achievements = generate_achievements(history=history)
    costs = generate_costs()
    notes = generate_notes()
    settings = generate_settings()
    notifications = generate_notifications()
    triggers = generate_triggers(history=history)

    data = {
        "version": get_database_version(),
        "exportedAt": format_datetime(datetime.now()),
        "achievements": achievements,
        "history": history,
        "settings": settings,
        "notifications": notifications,
        "costs": costs,
        "notes": notes,
        "triggers": triggers
    }

    export_to_json(data)

    statistics = Statistics(
        history=len(history),
        achievements=len(achievements),
        costs=len(costs),
        notes=len(notes),
        triggers=len(triggers)
    )
    statistics.summary()


if __name__ == "__main__":
    main()
