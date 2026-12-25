//! Rules and event handling. Android supplies local timezone data and performs effects.
mod bridge;

pub const SECOND: i64 = 1_000;
pub const TEST_DELAY: i64 = 30 * SECOND;
pub const WAKE_TIMEOUT: i64 = 45 * SECOND;
pub const MAX_WAKE_AGE: i64 = 60 * SECOND;
pub const NO_DAY: i64 = i64::MIN;

#[derive(Clone, Copy, Debug)]
pub struct Rule(pub [i32; 6]);

impl Rule {
    pub fn validate(&self) -> Result<(), &'static str> {
        let [hour, m0, m1, s0, s1, days] = self.0;
        if !(0..24).contains(&hour) {
            return Err("小时应为 0–23");
        }
        if [m0, m1, s0, s1].iter().any(|v| !(0..60).contains(v)) {
            return Err("分钟和秒数应为 0–59");
        }
        if m0 > m1 || s0 > s1 {
            return Err("起始值不能大于结束值");
        }
        if !(1..=127).contains(&days) {
            return Err("至少选择一天");
        }
        Ok(())
    }

    fn next<C: Calendar>(&self, now: i64, last: i64, clock: &mut C) -> Result<i64, C::Error> {
        let [hour, m0, m1, s0, s1, days] = self.0;
        let today = clock.day(now)?;
        // Epoch day zero is Thursday. A second week handles a skipped local hour.
        for day in today..=today + 14 {
            let weekday = (day + 3).rem_euclid(7);
            if day == last || days & (1 << weekday) == 0 {
                continue;
            }
            let times = clock.hour(day, hour)?;
            let mut valid = Vec::with_capacity(((m1 - m0 + 1) * (s1 - s0 + 1)) as usize);
            for m in m0..=m1 {
                for s in s0..=s1 {
                    let index = (m * 60 + s) as usize;
                    let t = match times.as_slice() {
                        [base] => base + index as i64 * SECOND,
                        full => full.get(index).copied().unwrap_or(i64::MIN),
                    };
                    if t > now {
                        valid.push(t);
                    }
                }
            }
            if !valid.is_empty() {
                let choice = clock.pick(valid.len())?;
                if let Some(t) = valid.get(choice) {
                    return Ok(*t);
                }
            }
        }
        Ok(0)
    }
}

pub trait Calendar {
    type Error;
    fn day(&mut self, epoch_ms: i64) -> Result<i64, Self::Error>;
    /// One starting instant for a linear hour, otherwise a table indexed by wall second.
    fn hour(&mut self, day: i64, hour: i32) -> Result<Vec<i64>, Self::Error>;
    fn pick(&mut self, count: usize) -> Result<usize, Self::Error>;
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum Event {
    Restore,
    Edit,
    Enable,
    Pause,
    Fire(i64),
    Test,
    TestFire(i64),
    Delete,
}
#[repr(i32)]
#[derive(Debug, PartialEq, Eq)]
pub enum Effect {
    Ignore,
    Schedule,
    Cancel,
    Open,
    Wake,
    Delete,
}
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct Task {
    pub enabled: bool,
    pub due: i64,
    pub last: i64,
}

impl Task {
    pub fn apply<C: Calendar>(
        &mut self,
        event: Event,
        rule: Rule,
        now: i64,
        needs_wake: bool,
        clock: &mut C,
    ) -> Result<Effect, C::Error> {
        use Event::*;
        let launch = if needs_wake {
            Effect::Wake
        } else {
            Effect::Open
        };
        match event {
            Delete => return Ok(Effect::Delete),
            Test => {
                self.due = now + TEST_DELAY;
                return Ok(Effect::Schedule);
            }
            Fire(at) | TestFire(at) if at <= 0 || at != self.due => return Ok(Effect::Ignore),
            TestFire(_) => {
                self.due = 0;
                return Ok(launch);
            }
            Fire(_) if !self.enabled => return Ok(Effect::Ignore),
            Fire(at) => self.last = clock.day(at)?,
            Pause => self.enabled = false,
            Enable => self.enabled = true,
            Restore if self.enabled && self.due > now => return Ok(Effect::Schedule),
            Restore | Edit => {}
        }
        if !self.enabled || rule.validate().is_err() {
            self.due = 0;
            return Ok(Effect::Cancel);
        }
        self.due = rule.next(now, self.last, clock)?;
        if matches!(event, Fire(_)) {
            Ok(launch)
        } else if self.due == 0 {
            Ok(Effect::Cancel)
        } else {
            Ok(Effect::Schedule)
        }
    }
}

pub fn accept_wake(
    issued: i64,
    now: i64,
    previous: i64,
    recreated: bool,
    same_target: bool,
) -> bool {
    same_target
        && issued >= 0
        && now >= issued
        && now - issued <= MAX_WAKE_AGE
        && (recreated || issued != previous)
}

#[cfg(test)]
mod tests;
