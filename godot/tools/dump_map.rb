# Prints one RPG Maker XP map and its tileset data as JSON: ruby dump_map.rb <game> <map id>
require "json"
class Table
  attr_reader :d
  def self._load(s); t = allocate; t.load(s); t; end
  def load(s); n = s.unpack("L5")[4]; @d = s[20, n * 2].unpack("s*"); end
end
class Color; def self._load(_); new; end; end
class Tone; def self._load(_); new; end; end
module RPG
  class Map; end; class Tileset; end; class AudioFile; end; class MoveRoute; end
  class MoveCommand; end; class EventCommand; end
  class Event; class Page; class Condition; end; class Graphic; end; end; end
end
def v(o, n) = o.instance_variable_get("@#{n}")
game, id = ARGV[0], ARGV[1].to_i
map = Marshal.load(File.binread("#{game}/Data/Map%03d.rxdata" % id))
ts = Marshal.load(File.binread("#{game}/Data/Tilesets.rxdata"))[v(map, :tileset_id)]
text = ->(s) { s.to_s.dup.force_encoding("utf-8") }
puts JSON.generate(
  width: v(map, :width), height: v(map, :height), data: v(map, :data).d,
  tileset: text.(v(ts, :tileset_name)), autotiles: v(ts, :autotile_names).map { |n| text.(n) },
  passages: v(ts, :passages).d, priorities: v(ts, :priorities).d)
