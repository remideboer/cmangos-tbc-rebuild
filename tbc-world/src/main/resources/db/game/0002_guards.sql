-- A direct DELETE of one of these would leave items without a place. Cascades do not fire triggers in MySQL, so
-- DELETE FROM owner passes.
DELIMITER $$
CREATE TRIGGER character_goes_with_its_owner BEFORE DELETE ON player_character FOR EACH ROW
  SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Delete the row in owner instead'$$

CREATE TRIGGER letter_with_items_stays BEFORE DELETE ON mail FOR EACH ROW
  IF EXISTS (SELECT 1 FROM mail_item WHERE mail_id = OLD.id) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'This letter still has items';
  END IF$$

CREATE TRIGGER filled_bag_stays BEFORE DELETE ON item FOR EACH ROW
  IF EXISTS (SELECT 1 FROM item_in_bag WHERE bag_id = OLD.id) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'This bag still has items';
  END IF$$
DELIMITER ;
