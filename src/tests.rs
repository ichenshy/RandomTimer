use super::*;
const DAY: i64 = 86_400_000;
const HOUR: i64 = 3_600_000;
const RULE: Rule = Rule([8, 0, 0, 0, 0, 127]);
struct Utc;
impl Calendar for Utc {
    type Error = std::convert::Infallible;
    fn day(&mut self, t: i64) -> Result<i64, Self::Error> {
        Ok(t.div_euclid(DAY))
    }
    fn hour(&mut self, day: i64, h: i32) -> Result<Vec<i64>, Self::Error> {
        Ok(vec![day * DAY + i64::from(h) * HOUR])
    }
    fn pick(&mut self, n: usize) -> Result<usize, Self::Error> {
        Ok(n - 1)
    }
}
fn task() -> Task {
    Task {
        enabled: true,
        due: 8 * HOUR,
        last: NO_DAY,
    }
}
#[test]
fn masks_starting_monday() {
    for mask in 1..=127i32 {
        let rule = Rule([8, 0, 0, 0, 0, mask]);
        let due = rule.next(4 * DAY, NO_DAY, &mut Utc).unwrap();
        assert_eq!(due, (4 + i64::from(mask.trailing_zeros())) * DAY + 8 * HOUR);
    }
}
#[test]
fn reject_invalid_configuration() {
    for data in [
        [24, 0, 1, 0, 1, 1],
        [1, 3, 1, 0, 1, 1],
        [1, 0, 1, 3, 2, 1],
        [1, 0, 1, 0, 60, 1],
        [1, 0, 1, 0, 1, 0],
        [1, 0, 1, 0, 1, 128],
    ] {
        assert!(Rule(data).validate().is_err());
    }
}
#[test]
fn stale_and_duplicate_alarms_are_inert() {
    let mut t = task();
    let now = t.due;
    assert_eq!(
        t.apply(Event::Fire(now - 1), RULE, now, true, &mut Utc),
        Ok(Effect::Ignore)
    );
    assert_eq!(
        t.apply(Event::Fire(now), RULE, now, true, &mut Utc),
        Ok(Effect::Wake)
    );
    assert_eq!((t.due, t.last), (now + DAY, 0));
    assert_eq!(
        t.apply(Event::Fire(now), RULE, now, false, &mut Utc),
        Ok(Effect::Ignore)
    );
    t.apply(
        Event::Edit,
        Rule([12, 0, 0, 0, 0, 127]),
        now,
        false,
        &mut Utc,
    )
    .unwrap();
    assert_eq!(t.due, DAY + 12 * HOUR);
}
#[test]
fn restore_pause_enable_delete() {
    let mut t = task();
    t.due += 1000;
    assert_eq!(
        t.apply(Event::Restore, RULE, 0, false, &mut Utc),
        Ok(Effect::Schedule)
    );
    assert_eq!(t.due, 8 * HOUR + 1000);
    assert_eq!(
        t.apply(Event::Pause, RULE, 0, false, &mut Utc),
        Ok(Effect::Cancel)
    );
    assert!(!t.enabled && t.due == 0);
    assert_eq!(
        t.apply(Event::Enable, RULE, 0, false, &mut Utc),
        Ok(Effect::Schedule)
    );
    assert_eq!(t, task());
    assert_eq!(
        t.apply(Event::Delete, RULE, 0, false, &mut Utc),
        Ok(Effect::Delete)
    );
}
#[test]
fn test_replaces_previous_without_marking_day() {
    let mut t = task();
    t.apply(Event::Test, RULE, 0, false, &mut Utc).unwrap();
    t.apply(Event::Test, RULE, 500, false, &mut Utc).unwrap();
    assert_eq!(
        t.apply(Event::TestFire(30000), RULE, 30000, false, &mut Utc),
        Ok(Effect::Ignore)
    );
    assert_eq!(
        t.apply(Event::TestFire(30500), RULE, 30500, false, &mut Utc),
        Ok(Effect::Open)
    );
    assert_eq!((t.due, t.last), (0, NO_DAY));
}
#[test]
fn wake_rejects_duplicates_expiry_and_retargeting() {
    assert!(accept_wake(1, 60001, 0, false, true));
    assert!(!accept_wake(1, 60002, 0, false, true));
    assert!(!accept_wake(1, 2, 1, false, true));
    assert!(accept_wake(1, 2, 1, true, true));
    assert!(!accept_wake(1, 2, 0, false, false));
}
