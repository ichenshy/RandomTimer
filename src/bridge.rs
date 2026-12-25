//! JNI boundary. Method names and action numbers match Plan.java.
use crate::*;
use jni::{
    errors::Result,
    objects::{JClass, JIntArray, JLongArray, JObject, JValue},
    sys::{jboolean, jint, jlong, jstring},
    JNIEnv,
};

struct AndroidCalendar<'a, 'local> {
    env: &'a mut JNIEnv<'local>,
    plan: &'a JObject<'local>,
}
impl Calendar for AndroidCalendar<'_, '_> {
    type Error = jni::errors::Error;
    fn day(&mut self, ms: i64) -> Result<i64> {
        self.env
            .call_method(self.plan, "day", "(J)J", &[ms.into()])?
            .j()
    }
    fn hour(&mut self, day: i64, hour: i32) -> Result<Vec<i64>> {
        let table = JLongArray::from(
            self.env
                .call_method(self.plan, "hour", "(JI)[J", &[day.into(), hour.into()])?
                .l()?,
        );
        let mut buf = vec![0; self.env.get_array_length(&table)? as usize];
        self.env.get_long_array_region(&table, 0, &mut buf)?;
        self.env.delete_local_ref(table)?;
        Ok(buf)
    }
    fn pick(&mut self, count: usize) -> Result<usize> {
        Ok(self
            .env
            .call_method(self.plan, "pick", "(I)I", &[(count as i32).into()])?
            .i()? as usize)
    }
}

fn read_rule(env: &JNIEnv, values: &JIntArray) -> Result<Rule> {
    let mut data = [0; 6];
    env.get_int_array_region(values, 0, &mut data)?;
    Ok(Rule(data))
}

fn transition<'l>(
    env: &mut JNIEnv<'l>,
    plan: &JObject<'l>,
    action: i32,
    at: i64,
    interactive: bool,
    locked: bool,
) -> Result<Effect> {
    let event = match action {
        0 => Event::Restore,
        1 => Event::Edit,
        2 => Event::Enable,
        3 => Event::Pause,
        4 => Event::Fire(at),
        5 => Event::Test,
        6 => Event::TestFire(at),
        7 => Event::Delete,
        _ => return Ok(Effect::Ignore),
    };
    let values = JIntArray::from(env.get_field(plan, "values", "[I")?.l()?);
    let rule = read_rule(env, &values)?;
    let now = env.get_field(plan, "now", "J")?.j()?;
    let mut task = Task {
        enabled: env.get_field(plan, "enabled", "Z")?.z()?,
        due: env.get_field(plan, "due", "J")?.j()?,
        last: env.get_field(plan, "last", "J")?.j()?,
    };
    let effect = task.apply(
        event,
        rule,
        now,
        !interactive || locked,
        &mut AndroidCalendar { env, plan },
    )?;
    env.set_field(plan, "enabled", "Z", JValue::Bool(task.enabled.into()))?;
    env.set_field(plan, "due", "J", task.due.into())?;
    env.set_field(plan, "last", "J", task.last.into())?;
    Ok(effect)
}

fn report(env: &mut JNIEnv, err: jni::errors::Error) {
    if matches!(env.exception_check(), Ok(false)) {
        let _ = env.throw_new("java/lang/IllegalStateException", err.to_string());
    }
}

#[no_mangle]
pub extern "system" fn Java_cn_local_weeklytimer_Plan_apply<'l>(
    mut env: JNIEnv<'l>,
    plan: JObject<'l>,
    action: jint,
    at: jlong,
    interactive: jboolean,
    locked: jboolean,
) -> jint {
    match transition(&mut env, &plan, action, at, interactive != 0, locked != 0) {
        Ok(effect) => effect as jint,
        Err(err) => {
            report(&mut env, err);
            Effect::Ignore as jint
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_cn_local_weeklytimer_Plan_validate(
    mut env: JNIEnv,
    _class: JClass,
    values: JIntArray,
) -> jstring {
    match read_rule(&env, &values).and_then(|rule| match rule.validate() {
        Ok(()) => Ok(std::ptr::null_mut()),
        Err(message) => Ok(env.new_string(message)?.into_raw()),
    }) {
        Ok(value) => value,
        Err(err) => {
            report(&mut env, err);
            std::ptr::null_mut()
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_cn_local_weeklytimer_Plan_acceptWake(
    _env: JNIEnv,
    _class: JClass,
    issued: jlong,
    now: jlong,
    previous: jlong,
    recreated: jboolean,
    same: jboolean,
) -> jboolean {
    accept_wake(issued, now, previous, recreated != 0, same != 0).into()
}
#[no_mangle]
pub extern "system" fn Java_cn_local_weeklytimer_Plan_wakeTimeout(
    _env: JNIEnv,
    _class: JClass,
) -> jlong {
    WAKE_TIMEOUT
}
